import android.os.SystemClock;
import android.view.InputEvent;
import android.view.MotionEvent;
import java.lang.reflect.Method;

/** Touch fingers x y dx dy startRadius endRadius millis taps */
public class Touch {
    static Object manager; static Method inject;
    public static void main(String[] a) throws Exception {
        int n = Integer.parseInt(a[0]);
        float x = Float.parseFloat(a[1]), y = Float.parseFloat(a[2]), dx = Float.parseFloat(a[3]), dy = Float.parseFloat(a[4]);
        float r0 = Float.parseFloat(a[5]), r1 = Float.parseFloat(a[6]); int ms = Integer.parseInt(a[7]); int taps = Integer.parseInt(a[8]);
        Class<?> c;
        try { c = Class.forName("android.hardware.input.InputManagerGlobal"); } catch (Exception e) { c = Class.forName("android.hardware.input.InputManager"); }
        manager = c.getMethod("getInstance").invoke(null);
        inject = c.getMethod("injectInputEvent", InputEvent.class, int.class);
        for (int t = 0; t < taps; t++) {
            long down = SystemClock.uptimeMillis();
            for (int i = 1; i <= n; i++) { send(down, i == 1 ? 0 : (MotionEvent.ACTION_POINTER_DOWN | ((i - 1) << 8)), i, n, x, y, r0); Thread.sleep(8); }
            int steps = ms / 12;
            for (int s = 1; s <= steps; s++) { float f = s / (float) steps; send(down, 2, n, n, x + dx * f, y + dy * f, r0 + (r1 - r0) * f); Thread.sleep(12); }
            for (int i = n; i >= 1; i--) { send(down, i == 1 ? 1 : (MotionEvent.ACTION_POINTER_UP | ((i - 1) << 8)), i, n, x + dx, y + dy, r1); Thread.sleep(6); }
            Thread.sleep(90);
        }
        System.exit(0);
    }
    static void send(long down, int action, int count, int n, float x, float y, float r) throws Exception {
        MotionEvent.PointerProperties[] p = new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] c = new MotionEvent.PointerCoords[count];
        for (int i = 0; i < count; i++) {
            p[i] = new MotionEvent.PointerProperties(); p[i].id = i; p[i].toolType = 1;
            c[i] = new MotionEvent.PointerCoords(); double w = 2 * Math.PI * i / n;
            c[i].x = (float) (x + r * Math.cos(w)); c[i].y = (float) (y + r * Math.sin(w)); c[i].pressure = 1; c[i].size = 1;
        }
        MotionEvent e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, count, p, c, 0, 0, 1, 1, 0, 0, 0x1002, 0);
        inject.invoke(manager, e, 0);
    }
}
