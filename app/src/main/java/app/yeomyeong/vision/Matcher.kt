package app.yeomyeong.vision

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.calib3d.Calib3d
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.DMatch
import org.opencv.core.Mat
import org.opencv.core.MatOfDMatch
import org.opencv.core.MatOfKeyPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.features2d.BFMatcher
import org.opencv.features2d.ORB
import org.opencv.imgproc.Imgproc

/**
 * 인터넷 없이 폰 안에서 두 장면이 같은 곳인지 본다.
 * ORB 특징점 → 비율 검사 → RANSAC 호모그래피로 "같은 평면 위에서 함께 움직이는 점"의 수를 센다.
 * 기준은 견본 사진으로 맞췄다: 같은 곳(다른 각도·어두움) 93개 이상, 비슷한 다른 곳 13개 이하.
 */
class Features internal constructor(val keypoints: MatOfKeyPoint, val descriptors: Mat) {
    val count get() = keypoints.rows()
    fun release() { keypoints.release(); descriptors.release() }
}

data class MatchResult(val good: Int, val inliers: Int) {
    val pass get() = inliers >= Matcher.PASS_INLIERS && inliers >= good * 0.3
    val strong get() = inliers >= Matcher.STRONG_INLIERS
    /** 0~1, 화면의 막대용 */
    val progress get() = ((inliers - 6).toFloat() / (Matcher.PASS_INLIERS - 6)).coerceIn(0f, 1f)
}

object Matcher {
    const val PASS_INLIERS = 25
    const val STRONG_INLIERS = 45
    const val MIN_DISTINCT = 80
    private const val LONG_SIDE = 640.0

    private val ready by lazy { OpenCVLoader.initLocal() }

    fun ensureLoaded(): Boolean = ready

    private val orb by lazy {
        ensureLoaded()
        ORB.create(1200, 1.2f, 8, 19, 0, 2, 0 /* HARRIS */, 19, 10)
    }
    private val clahe by lazy { ensureLoaded(); Imgproc.createCLAHE(2.5, Size(8.0, 8.0)) }

    /** 회색조 Mat에서 특징을 뽑는다. 입력은 건드리지 않는다. */
    @Synchronized
    fun extract(gray: Mat): Features {
        ensureLoaded()
        val scale = LONG_SIDE / maxOf(gray.cols(), gray.rows())
        val small = Mat()
        Imgproc.resize(gray, small, Size(gray.cols() * scale, gray.rows() * scale), 0.0, 0.0, Imgproc.INTER_AREA)
        val eq = Mat()
        clahe.apply(small, eq)
        small.release()
        val kp = MatOfKeyPoint()
        val des = Mat()
        orb.detectAndCompute(eq, Mat(), kp, des)
        eq.release()
        return Features(kp, des)
    }

    fun extract(bitmap: Bitmap): Features {
        ensureLoaded()
        val rgba = Mat()
        Utils.bitmapToMat(bitmap, rgba)
        val gray = Mat()
        Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
        rgba.release()
        return extract(gray).also { gray.release() }
    }

    /** 카메라 프레임의 밝기(Y) 면만 쓴다. ORB는 회전에 강해서 돌리지 않는다. */
    fun extract(image: ImageProxy): Features {
        ensureLoaded()
        val plane = image.planes[0]
        val w = image.width
        val h = image.height
        val stride = plane.rowStride
        val buf = plane.buffer.duplicate().apply { rewind() }
        val bytes = ByteArray(w * h)
        if (stride == w) {
            buf.get(bytes, 0, minOf(bytes.size, buf.remaining()))
        } else {
            val row = ByteArray(stride)
            for (y in 0 until h) {
                val len = minOf(stride, buf.remaining())
                buf.get(row, 0, len)
                System.arraycopy(row, 0, bytes, y * w, minOf(w, len))
            }
        }
        val gray = Mat(h, w, CvType.CV_8UC1)
        gray.put(0, 0, bytes)
        return extract(gray).also { gray.release() }
    }

    fun compare(a: Features, b: Features): MatchResult {
        if (a.count < 30 || b.count < 30 || a.descriptors.empty() || b.descriptors.empty()) return MatchResult(0, 0)
        val matcher = BFMatcher.create(Core.NORM_HAMMING, false)
        val knn = ArrayList<MatOfDMatch>()
        matcher.knnMatch(a.descriptors, b.descriptors, knn, 2)
        val good = ArrayList<DMatch>()
        for (m in knn) {
            val pair = m.toArray()
            if (pair.size == 2 && pair[0].distance < 0.8f * pair[1].distance) good.add(pair[0])
            m.release()
        }
        if (good.size < 10) return MatchResult(good.size, 0)
        val ka = a.keypoints.toArray()
        val kb = b.keypoints.toArray()
        val pa = MatOfPoint2f(*good.map { Point(ka[it.queryIdx].pt.x, ka[it.queryIdx].pt.y) }.toTypedArray())
        val pb = MatOfPoint2f(*good.map { Point(kb[it.trainIdx].pt.x, kb[it.trainIdx].pt.y) }.toTypedArray())
        val mask = Mat()
        val h = Calib3d.findHomography(pa, pb, Calib3d.RANSAC, 8.0, mask)
        val inliers = if (h.empty() || mask.empty()) 0 else Core.countNonZero(mask)
        pa.release(); pb.release(); mask.release(); h.release()
        return MatchResult(good.size, inliers)
    }

    /**
     * 등록할 사진이 아침에 다시 알아볼 만큼 특징이 있는지 본다.
     * 사진을 조금 비틀고 어둡게·흐리게 만든 뒤에도 자기 자신과 맞는지 센다. 흰 벽은 5개 남짓.
     */
    fun distinctiveness(bitmap: Bitmap): Int {
        ensureLoaded()
        val rgba = Mat()
        Utils.bitmapToMat(bitmap, rgba)
        val gray = Mat()
        Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
        rgba.release()
        val w = gray.cols().toDouble()
        val h = gray.rows().toDouble()
        val src = MatOfPoint2f(Point(0.0, 0.0), Point(w, 0.0), Point(w, h), Point(0.0, h))
        val dst = MatOfPoint2f(Point(w * .06, h * .04), Point(w * .95, 0.0), Point(w, h * .97), Point(w * .03, h))
        val m = Imgproc.getPerspectiveTransform(src, dst)
        val warped = Mat()
        Imgproc.warpPerspective(gray, warped, m, gray.size(), Imgproc.INTER_LINEAR, Core.BORDER_REFLECT)
        val dark = Mat()
        warped.convertTo(dark, -1, 0.55, 0.0)
        Imgproc.GaussianBlur(dark, dark, Size(5.0, 5.0), 0.0)
        val noise = Mat(dark.size(), dark.type())
        Core.randn(noise, 0.0, 5.0)
        Core.add(dark, noise, dark)
        val fa = extract(gray)
        val fb = extract(dark)
        val result = compare(fa, fb).inliers
        listOf(gray, warped, dark, noise, m, src, dst).forEach { it.release() }
        fa.release(); fb.release()
        return result
    }
}
