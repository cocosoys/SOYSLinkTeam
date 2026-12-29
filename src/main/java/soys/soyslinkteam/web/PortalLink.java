package soys.soyslinkteam.web;

import com.github.cocosoys.mc.soyshttpovermc.HttpOverMcPlugin;
import com.github.cocosoys.mc.soyshttpovermc.HttpOverMcPluginProxy;
import com.github.cocosoys.mc.soyshttpovermc.util.LinkMessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import soys.soyslinkteam.SOYSLinkTeam;
import soys.soyslinkteam.util.Constants;
import soys.soyslinkteam.util.Text;

/**
 * 玩家门户网页链接解析与游戏内可点击消息工具。
 *
 * <p>地址组成（无 IP / 端口硬编码）：
 * <ul>
 *   <li>协议：core 网关 TLS 启用 → {@code https}，否则 {@code http}（与 core 实际监听一致）；</li>
 *   <li>域名 / IP：core 的 {@code getMcHost()}（自动优先读 core config.yml 的 {@code mc.public-host}）；</li>
 *   <li>端口：core 的 {@code getMcPort()}（自动优先读 core config.yml 的 {@code mc.public-port}）；</li>
 *   <li>路径：{@code /web/plugins/<owner>/portal}（owner 取插件运行名，与前端 {@code /portal} 路由一致）。</li>
 * </ul>
 */
public final class PortalLink {

    private PortalLink() {
    }

    /** 玩家门户相对网关根的路径（用于声明页、日志等展示）。 */
    public static String portalPath(SOYSLinkTeam plugin) {
        return "/web/plugins/" + plugin.getName() + "/portal";
    }

    /** 计算完整玩家门户 URL（core 网关未就绪时返回 null）。 */
    public static String resolveUrl(SOYSLinkTeam plugin) {
        HttpOverMcPlugin host = findHost(plugin);
        if (host == null) {
            return null;
        }
        HttpOverMcPluginProxy delegate = host.getDelegate();
        if (delegate == null) {
            return null;
        }
        String scheme = delegate.isTlsEnabled() ? "https" : "http";
        String hostName = delegate.getMcHost();
        if (hostName == null || hostName.trim().isEmpty()) {
            hostName = "127.0.0.1";
        }
        hostName = hostName.trim();
        if (hostName.indexOf(':') >= 0 && !hostName.startsWith("[")) {
            hostName = "[" + hostName + "]";
        }
        int port = delegate.getMcPort();
        StringBuilder sb = new StringBuilder();
        sb.append(scheme).append("://").append(hostName);
        boolean defaultPort = ("http".equals(scheme) && port == 80)
                || ("https".equals(scheme) && port == 443);
        if (port > 0 && !defaultPort) {
            sb.append(':').append(port);
        }
        sb.append(portalPath(plugin));
        return sb.toString();
    }

    /**
     * 向指令发送者发送玩家门户入口：
     * <ul>
     *   <li>玩家：发送带 ClickEvent(OPEN_URL) 的可点击消息 + 一行明文 URL 便于复制；</li>
     *   <li>控制台等非玩家：发送纯文本 URL。</li>
     * </ul>
     */
    public static void sendTo(CommandSender sender, SOYSLinkTeam plugin) {
        if (sender == null || plugin == null) {
            return;
        }
        String url = resolveUrl(plugin);
        if (url == null) {
            Text.send(sender, plugin.getMessageManager().t(
                    "web.portal.link-unavailable", "&c队伍网页服务未启用，暂时无法提供玩家门户链接"));
            return;
        }
        if (sender instanceof Player) {
            String line = plugin.getMessageManager().t("web.portal.link-line",
                    "&a队伍门户 &8» &b%url_点击这里打开玩家门户%");
            LinkMessageUtil.send((Player) sender, url, line);
        }
        Text.send(sender, plugin.getMessageManager().t("web.portal.link-raw",
                "&7网页地址：&f{0}", url));
    }

    private static HttpOverMcPlugin findHost(SOYSLinkTeam plugin) {
        try {
            Plugin p = Bukkit.getPluginManager().getPlugin(Constants.HOST_PLUGIN);
            if (p instanceof HttpOverMcPlugin && p.isEnabled()) {
                return (HttpOverMcPlugin) p;
            }
        } catch (Throwable ignored) {
            // 类未加载 / 网关未启用时走下方兜底
        }
        try {
            return HttpOverMcPlugin.getInstance();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
