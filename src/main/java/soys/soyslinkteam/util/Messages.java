package soys.soyslinkteam.util;

import soys.soyslinkteam.config.MessageManager;

/**
 * 静态工具类的 i18n 访问门面。
 *
 * <p>{@link soys.soyslinkteam.spring.support.TeamVoAssembler} 等纯静态工具没有插件实例，
 * 无法直接取 {@link MessageManager}。插件启用时把管理实例注入此处，
 * 静态工具通过 {@link #t(String, String, Object...)} 读取文案；
 * 未注入（单测 / 初始化早期）时自动回落调用方给出的中文兜底值。</p>
 */
public final class Messages {

    private static volatile MessageManager delegate;

    private Messages() {
    }

    public static void init(MessageManager manager) {
        delegate = manager;
    }

    /**
     * @param key      language 文件中的键
     * @param fallback 键缺失时的兜底文本（即代码内原中文）
     * @param args     位置参数 {0} {1} …
     */
    public static String t(String key, String fallback, Object... args) {
        MessageManager manager = delegate;
        return manager == null ? fallback : manager.t(key, fallback, args);
    }
}
