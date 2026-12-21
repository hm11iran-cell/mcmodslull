package dev.pipboy.pixelated.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Isolated, reflection-based access to the few vanilla calls whose exact shape is not confirmed for every target
 * version: drawing an item icon, reading tooltip lines and reading two optional item components. Every lookup runs once.
 * When one fails the feature degrades (a text initial instead of an icon, "UNKNOWN" instead of a value) and nothing
 * is ever thrown into the render loop. Once a target version's signatures are confirmed in-game these can become
 * direct calls.
 */
public final class McBridge {
    private McBridge() {}

    // ------------------------------------------------------------------ item icon
    private static MethodHandle itemHandle;
    private static boolean itemLooked, itemBroken;

    /** Draws the 16x16 item icon at (x, y) in the current pose. Returns false when the call is unavailable. */
    public static boolean drawItem(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        if (itemBroken) return false;
        try {
            if (!itemLooked) {
                itemLooked = true;
                for (String name : new String[]{"item", "renderItem"}) {
                    for (Method m : GuiGraphicsExtractor.class.getMethods()) {
                        Class<?>[] p = m.getParameterTypes();
                        if (m.getName().equals(name) && p.length == 3 && p[0] == ItemStack.class && p[1] == int.class && p[2] == int.class
                                && !Modifier.isStatic(m.getModifiers())) {
                            itemHandle = MethodHandles.publicLookup().unreflect(m).asType(
                                    MethodType.methodType(void.class, GuiGraphicsExtractor.class, ItemStack.class, int.class, int.class));
                            break;
                        }
                    }
                    if (itemHandle != null) break;
                }
                if (itemHandle == null) { itemBroken = true; System.err.println("[pipboy_pixelated] item icon call not found; using text initials"); return false; }
            }
            itemHandle.invokeExact(g, stack, x, y);
            return true;
        } catch (Throwable t) {
            itemBroken = true;
            System.err.println("[pipboy_pixelated] item icon draw failed, using text initials: " + t);
            return false;
        }
    }

    // ------------------------------------------------------------------ tooltip lines
    private static Method tipMethod;
    private static Method[] tipCtxFactories;
    private static Object tipFlag;
    private static boolean tipLooked, tipBroken;
    private static int tipFailures;

    /** Plain tooltip text lines (first line is the name), or null when they cannot be read right now. */
    public static List<String> tooltip(ItemStack stack) {
        if (tipBroken) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return null;
        try {
            if (!tipLooked) lookupTooltip();
            if (tipMethod == null) return null;
            Object ctx = null;
            for (Method f : tipCtxFactories) {
                Class<?> pt = f.getParameterTypes()[0];
                if (pt.isInstance(mc.level)) { ctx = f.invoke(null, mc.level); break; }
                Object reg = mc.level.registryAccess();
                if (pt.isInstance(reg)) { ctx = f.invoke(null, reg); break; }
            }
            if (ctx == null) throw new IllegalStateException("no tooltip context factory fits");
            Object res = tipMethod.invoke(stack, ctx, mc.player, tipFlag);
            List<String> out = new ArrayList<>();
            for (Object o : (List<?>) res) if (o instanceof Component c) out.add(c.getString());
            tipFailures = 0;
            return out;
        } catch (Throwable t) {
            if (++tipFailures >= 5) { tipBroken = true; System.err.println("[pipboy_pixelated] tooltip lookup disabled: " + t); }
            return null;
        }
    }

    private static void lookupTooltip() throws Exception {
        tipLooked = true;
        for (Method m : ItemStack.class.getMethods()) {
            if (m.getName().equals("getTooltipLines") && m.getParameterCount() == 3 && List.class.isAssignableFrom(m.getReturnType())) { tipMethod = m; break; }
        }
        if (tipMethod == null) { tipBroken = true; return; }
        Class<?>[] p = tipMethod.getParameterTypes();
        List<Method> fs = new ArrayList<>();
        for (Method m : p[0].getMethods()) {
            if (m.getName().equals("of") && Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1) fs.add(m);
        }
        tipCtxFactories = fs.toArray(new Method[0]);
        tipFlag = p[2].getField("NORMAL").get(null);
        if (tipCtxFactories.length == 0 || tipFlag == null) { tipBroken = true; tipMethod = null; }
    }

    // ------------------------------------------------------------------ optional components
    private static Object foodType, enchantType;
    private static boolean compLooked;

    private static void lookupComponents() {
        compLooked = true;
        try {
            Class<?> dc = Class.forName("net.minecraft.core.component.DataComponents");
            try { foodType = dc.getField("FOOD").get(null); } catch (ReflectiveOperationException ignored) {}
            try { enchantType = dc.getField("ENCHANTABLE").get(null); } catch (ReflectiveOperationException ignored) {}
        } catch (ReflectiveOperationException ignored) {}
    }

    private static Object component(ItemStack stack, Object type) {
        if (type == null) return null;
        try {
            Method get = null;
            for (Method m : ItemStack.class.getMethods()) {
                if (m.getName().equals("get") && m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(type)) { get = m; break; }
            }
            return get == null ? null : get.invoke(stack, type);
        } catch (ReflectiveOperationException | RuntimeException e) { return null; }
    }

    private static Object call(Object o, String name) {
        try { return o.getClass().getMethod(name).invoke(o); } catch (ReflectiveOperationException | RuntimeException e) { return null; }
    }

    /** Hunger points restored, or -1 when the item is not food or the value cannot be read. */
    public static int foodNutrition(ItemStack s) {
        if (!compLooked) lookupComponents();
        Object f = component(s, foodType);
        Object v = f == null ? null : call(f, "nutrition");
        return v instanceof Integer i ? i : -1;
    }

    /** Saturation restored, or -1 when unavailable. */
    public static float foodSaturation(ItemStack s) {
        if (!compLooked) lookupComponents();
        Object f = component(s, foodType);
        Object v = f == null ? null : call(f, "saturation");
        return v instanceof Float x ? x : -1f;
    }

    /** Enchantability value, or -1 when the item has none or it cannot be read. */
    public static int enchantability(ItemStack s) {
        if (!compLooked) lookupComponents();
        Object e = component(s, enchantType);
        Object v = e == null ? null : call(e, "value");
        return v instanceof Integer i ? i : -1;
    }
}
