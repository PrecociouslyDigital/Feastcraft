package feastcraft.harness;

import com.mojang.blaze3d.platform.Window;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.lwjgl.glfw.GLFW;

/** Mouse clicks, fed to the client's mouse handler as GLFW would feed them. */
final class Mouse {
    // MouseHandler.onMove and onPress. Looked up by SRG name, which works in dev and in the real pack.
    private static final Method ON_MOVE =
            ObfuscationReflectionHelper.findMethod(MouseHandler.class, "m_91561_", long.class, double.class, double.class);
    private static final Method ON_PRESS =
            ObfuscationReflectionHelper.findMethod(MouseHandler.class, "m_91530_", long.class, int.class, int.class, int.class);

    private Mouse() {
    }

    /**
     * Left-clicks at a point in screenshot pixels. GLFW uses window points, which are fewer than
     * pixels on a Retina display, so the point is converted.
     */
    static void click(double x, double y) {
        MouseHandler handler = Minecraft.getInstance().mouseHandler;
        Window window = Minecraft.getInstance().getWindow();
        double pointsPerPixel = (double) window.getScreenWidth() / window.getWidth();
        invoke(ON_MOVE, handler, window.getWindow(), x * pointsPerPixel, y * pointsPerPixel);
        invoke(ON_PRESS, handler, window.getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_PRESS, 0);
        invoke(ON_PRESS, handler, window.getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_RELEASE, 0);
    }

    private static void invoke(Method method, MouseHandler handler, Object... args) {
        try {
            method.invoke(handler, args);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(method.getName(), e.getCause());
        }
    }
}
