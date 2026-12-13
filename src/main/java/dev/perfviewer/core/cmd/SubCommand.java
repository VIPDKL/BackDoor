package dev.perfviewer.core.cmd;

/** 一条子命令。advanced 为真表示需要授权玩家才能用。 */
public interface SubCommand {

    /** 子命令名，小写，用于路由匹配。 */
    String name();

    /** 是否需要授权。控制台与默认 OP 都不在授权名单里。 */
    boolean advanced();

    /** 是否对所有人开放。为真时跳过基础权限门，由命令自己校验口令。 */
    default boolean open() { return false; }

    /** 执行。返回值为命令是否被处理。 */
    boolean run(Object sender, String[] args);
}
