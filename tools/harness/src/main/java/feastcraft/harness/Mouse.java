package feastcraft.harness;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;

/** Mouse clicks, fed to the client's mouse handler as GLFW would feed them. */
final class Mouse {
    // The harness only runs in dev, where the client has Mojang's names.
    private static final Method ON_MOVE = handlerMethod("onMove", long.class, double.class, double.class);
    private static final Method ON_PRESS = handlerMethod("onPress", long.class, int.class, int.class, int.class);

    private Mouse() {
    }

    /** Left-clicks at a point in window pixels, the same pixels as a screenshot's. */
    static void click(double x, double y) {
        MouseHandler handler = Minecraft.getInstance().mouseHandler;
        long window = Minecraft.getInstance().getWindow().getWindow();
        invoke(ON_MOVE, handler, window, x, y);
        invoke(ON_PRESS, handler, window, GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_PRESS, 0);
        invoke(ON_PRESS, handler, window, GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_RELEASE, 0);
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

    private static Method handlerMethod(String name, Class<?>... parameters) {
        try {
            Method method = MouseHandler.class.getDeclaredMethod(name, parameters);
            method.setAccessible(true);
            return method;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }
}
