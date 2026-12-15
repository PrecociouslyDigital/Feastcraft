package feastcraft.harness;

import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.lwjgl.glfw.GLFW;

/**
 * Key presses and typed text, fed to the client's keyboard handler as GLFW would feed them, so
 * screens and mods see real typing.
 */
final class Keyboard {
    // KeyboardHandler.charTyped. Looked up by SRG name, which works in dev and in the real pack.
    private static final Method CHAR_TYPED =
            ObfuscationReflectionHelper.findMethod(KeyboardHandler.class, "m_90889_", long.class, int.class, int.class);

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
}
