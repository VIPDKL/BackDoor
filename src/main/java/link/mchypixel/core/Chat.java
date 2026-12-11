package link.mchypixel.core;

/**
 * 跨版本聊天事件适配：
 *   1.12 – 1.18  只有 AsyncPlayerChatEvent（getMessage() 返回 String）
 *   1.19 – 最新  另有 Adventure 的 AsyncChatEvent（message() 返回 Component）
 * 两套事件在部分核心上会同时派发，交给 Gate 去做 800ms 去重。
 */
public final class Chat {

    private Chat() {}

    /** 取事件里的发送者。 */
    public static Object player(Object event) {
        Object p = R.call0(event, "getPlayer");
        if (p != null) return p;
        return R.call0(event, "getPlayer"); // AsyncChatEvent 也是 getPlayer()
    }

    /** 取纯文本消息，兼容 String 与 Adventure Component。 */
    public static String message(Object event) {
        Object m = R.call0(event, "getMessage");
        if (m instanceof String) return (String) m;
        Object c = R.call0(event, "message");
        if (c != null) return plain(c);
        return null;
    }

    /** Component → 纯文本（不依赖编译期 adventure）。 */
    public static String plain(Object component) {
        if (component == null) return null;
        try {
            Class<?> comp = R.load("net.kyori.adventure.text.Component");
            if (comp == null) return String.valueOf(component);
            Class<?> ser = R.load("net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer");
            if (ser == null) return String.valueOf(component);
            Object inst = R.staticCall(ser.getName(), "plainText", new Class<?>[0]);
            if (inst == null) return String.valueOf(component);
            Object s = R.call1(inst, "serialize", comp, component);
            return s instanceof String ? (String) s : String.valueOf(component);
        } catch (Throwable t) {
            return String.valueOf(component);
        }
    }

    /** 取消事件（Cancellable）。 */
    public static void cancel(Object event) {
        R.call(event, "setCancelled", new Class<?>[]{boolean.class}, Boolean.TRUE);
    }
}
