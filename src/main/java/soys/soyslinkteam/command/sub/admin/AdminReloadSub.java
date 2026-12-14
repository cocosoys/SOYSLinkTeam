package soys.soyslinkteam.command.sub.admin;

import soys.soyslinkteam.util.Permissions;
import org.bukkit.command.CommandSender;
import soys.soyslinkteam.SOYSLinkTeam;
import soys.soyslinkteam.command.SubCommand;

import java.util.Arrays;
import java.util.List;

/**
 * /teamadmin reload — 重载配置文件与全部模块。
 */
public class AdminReloadSub extends SubCommand {

    public AdminReloadSub(SOYSLinkTeam plugin) {
        super(plugin);
    }

    @Override
    public String getName() {
        return "reload";
    }

    @Override
    public List<String> getAliases() {
        return Arrays.asList("重载", "rl");
    }

    @Override
    public String getPermission() {
        return Permissions.ADMIN_RELOAD;
    }

    @Override
    public void execute(CommandSender sender, String label, String[] args) {
        long start = System.currentTimeMillis();
        try {
            plugin.reloadConfiguration();
            long ms = System.currentTimeMillis() - start;
            msg(sender, "soyslinkteam.general.reload-success", ms);
        } catch (Exception e) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "重载配置失败", e);
            msg(sender, "soyslinkteam.general.reload-failed");
        }
    }
}
