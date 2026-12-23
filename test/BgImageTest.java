import com.gin.ginboard.BgImage;
import java.util.Arrays;

public class BgImageTest {
    static int fail = 0;

    static void ok(boolean c, String m) {
        if (!c) { fail++; System.out.println("FAIL " + m); }
    }

    public static void main(String[] a) {
        ok(Arrays.equals(BgImage.cropRect(1000, 1000, 400, 200), new int[]{0, 250, 1000, 500}), "crop square");
        ok(Arrays.equals(BgImage.cropRect(1000, 500, 400, 200), new int[]{0, 0, 1000, 500}), "crop same ratio");
        ok(Arrays.equals(BgImage.cropRect(500, 1000, 1000, 500), new int[]{0, 375, 500, 250}), "crop tall");
        ok(Arrays.equals(BgImage.cropRect(2000, 500, 400, 200), new int[]{500, 0, 1000, 500}), "crop wide");

        int[] d = {0xFFFFFFFF, 0xFF000000};
        BgImage.dim(d, 50);
        ok(d[0] == 0xFF7F7F7F || d[0] == 0xFF808080, "dim white " + Integer.toHexString(d[0]));
        ok(d[1] == 0xFF000000, "dim black");
        int[] d0 = {0xFF123456};
        BgImage.dim(d0, 0);
        ok(d0[0] == 0xFF123456, "dim 0");

        int w = 9, h = 7;
        int[] flat = new int[w * h];
        Arrays.fill(flat, 0xFF3366CC);
        int[] f2 = flat.clone();
        BgImage.blur(f2, w, h, 3);
        ok(Arrays.equals(flat, f2), "blur flat keeps color incl. edges");
        int[] f3 = flat.clone();
        BgImage.blur(f3, w, h, 0);
        ok(Arrays.equals(flat, f3), "blur r=0");

        int[] dot = new int[w * h];
        Arrays.fill(dot, 0xFF000000);
        dot[3 * w + 4] = 0xFFFFFFFF;
        BgImage.blur(dot, w, h, 1);
        ok((dot[3 * w + 5] & 0xFF) > 0 && (dot[4 * w + 4] & 0xFF) > 0, "blur spreads");
        ok((dot[3 * w + 4] & 0xFF) < 255, "blur center darker");
        boolean alpha = true;
        for (int p : dot) if ((p >>> 24) != 0xFF) alpha = false;
        ok(alpha, "blur keeps alpha");

        ok(BgImage.exifDegrees(1) == 0 && BgImage.exifDegrees(6) == 90 && BgImage.exifDegrees(3) == 180 && BgImage.exifDegrees(8) == 270 && BgImage.exifDegrees(0) == 0, "exif degrees");
        ok(BgImage.dimMul(0) == 0xFFFFFF, "dimMul 0");
        int m = BgImage.dimMul(50);
        ok(m == 0x7F7F7F || m == 0x808080, "dimMul 50 " + Integer.toHexString(m));
        ok(BgImage.dimMul(100) == 0, "dimMul 100");
        System.out.println(fail == 0 ? "BgImageTest: ALL OK" : "BgImageTest: " + fail + " failures");
        System.exit(fail == 0 ? 0 : 1);
    }
}
