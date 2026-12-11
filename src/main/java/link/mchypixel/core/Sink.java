package link.mchypixel.core;

/** 事件出口：不管事件从哪注册进来，都汇到这一个入口。 */
public interface Sink {
    void on(Object event);
}
