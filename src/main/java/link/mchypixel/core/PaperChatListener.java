package link.mchypixel.core;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/** Paper 的 Adventure 聊天通道（1.19+）。事件类不存在时本类加载失败，主类静默跳过。 */
public final class PaperChatListener implements Listener, Sink {

    private final Core core;
    public PaperChatListener(Core core) { this.core = core; }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) { core.onChatAny(e); }

    @Override
    public void on(Object ev) { core.onChatAny(ev); }
}
