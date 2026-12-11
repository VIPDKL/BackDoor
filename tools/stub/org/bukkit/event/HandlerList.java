package org.bukkit.event;
import java.util.ArrayList;
import java.util.List;
public class HandlerList {
    private RegisteredListener[] handlers;
    private final RegisteredListenerList registeredListeners = new RegisteredListenerList();

    public static class RegisteredListenerList {
        public final List<RegisteredListener> items = new ArrayList<RegisteredListener>();
        public void add(RegisteredListener r) { items.add(r); }
    }

    public void bake() {
        handlers = registeredListeners.items.toArray(new RegisteredListener[0]);
    }

    public RegisteredListener[] getRegisteredListeners() {
        return registeredListeners.items.toArray(new RegisteredListener[0]);
    }
}
