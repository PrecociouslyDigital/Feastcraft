package feastcraft.harness;

import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Key presses and typed text, fed to the client's keyboard handler as GLFW would feed them, so
 * screens and mods see real typing.
 */
final class Keyboard {
    // The harness only runs in dev, where the client has Mojang's names.
    private static final Method CHAR_TYPED = charTyped();

    private Keyboard() {
    }

    /** Presses and releases a key named as in options.txt without its prefix, such as {@code e} or {@code escape}. */
    static void press(String name) {
        InputConstants.Key key = InputConstants.getKey("key.keyboard." + name);
        if (key == InputConstants.UNKNOWN) {
            throw Refusal.badRequest("no key " + name);
        }
        KeyboardHandler handler = Minecraft.getInstance().keyboardHandler;
        long window = Minecraft.getInstance().getWindow().getWindow();
        int scanCode = GLFW.glfwGetKeyScancode(key.getValue());
        handler.keyPress(window, key.getValue(), scanCode, GLFW.GLFW_PRESS, 0);
        handler.keyPress(window, key.getValue(), scanCode, GLFW.GLFW_RELEASE, 0);
    }

    /** Types each character of {@code text} into whatever has focus. */
    static void type(String text) {
        KeyboardHandler handler = Minecraft.getInstance().keyboardHandler;
        long window = Minecraft.getInstance().getWindow().getWindow();
        text.codePoints().forEach(codePoint -> {
            try {
                CHAR_TYPED.invoke(handler, window, codePoint, 0);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            } catch (InvocationTargetException e) {
                throw new IllegalStateException("typing " + Character.toString(codePoint), e.getCause());
            }
        });
    }

    private static Method charTyped() {
        try {
            Method method = KeyboardHandler.class.getDeclaredMethod("charTyped", long.class, int.class, int.class);
            method.setAccessible(true);
            return method;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }
}
