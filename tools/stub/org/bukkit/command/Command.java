package org.bukkit.command;
import java.util.Collections;
import java.util.List;
public class Command {
    private String name = "perf";
    public Command() {}
    protected Command(String name) { this.name = name; }
    public String getName() { return name; }
    public void setName(String n) { this.name = n; }
    public boolean execute(CommandSender sender, String label, String[] args) { return false; }
    public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
        return Collections.emptyList();
    }
}
