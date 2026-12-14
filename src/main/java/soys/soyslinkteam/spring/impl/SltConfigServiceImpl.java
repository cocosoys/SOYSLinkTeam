package soys.soyslinkteam.spring.impl;

import soys.soyslinkteam.util.Constants;
import com.github.cocosoys.mc.soyshttpovermc.platform.PlatformYaml;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.util.ConfigUtil;
import soys.soyslinkteam.SOYSLinkTeam;
import soys.soyslinkteam.spring.entity.SltConfigFile;
import soys.soyslinkteam.spring.entity.vo.SltConfigFileVo;
import soys.soyslinkteam.spring.entity.vo.SltConfigSaveVo;
import soys.soyslinkteam.spring.service.SltConfigService;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 队伍插件配置文件编辑实现：目标目录 = owner 插件（SOYSLinkTeam）自己的数据目录。
 *
 * <p>构造器注入 owner 插件实例，按 {@code plugin.getDataFolder()} 解析，不写死任何插件名。</p>
 *
 * <p>读写全部复用平台层：{@link PlatformYaml#load}/{@link PlatformYaml#save}
 * （统一接管编码差异，低版本 UTF-8 不乱码）+ {@link ConfigUtil#toMap}/{@link ConfigUtil#toYaml}
 * （YAML ↔ Map 递归转换）。本实现不做任何文件层解析，不绑定具体版本。
 * 全量写回（注释不保留），保存后提示 /teamadmin reload 热重载。</p>
 */
public class SltConfigServiceImpl implements SltConfigService {

    private final SOYSLinkTeam plugin;

    public SltConfigServiceImpl(SOYSLinkTeam plugin) {
        this.plugin = plugin;
    }

    /** 取网页层文案：命中 language/web.* 用语言文件，缺失时回落原中文。 */
    private String msg(String key, String fallback, Object... args) {
        return plugin.getMessageManager().t(key, fallback, args);
    }

    @Override
    public AjaxResult list() {
        try {
            List<SltConfigFileVo> rows = new ArrayList<>();
            for (SltConfigFile f : SltConfigFile.values()) {
                SltConfigFileVo vo = new SltConfigFileVo();
                vo.setId(f.getId());
                vo.setName(f.getName());
                vo.setFile(f.getFile());
                vo.setDesc(f.getDesc());
                rows.add(vo);
            }
            return AjaxResult.success(rows);
        } catch (Throwable t) {
            return AjaxResult.error(msg("web.config.list-failed", "配置清单查询失败：{0}", t.getMessage()));
        }
    }

    @Override
    public AjaxResult load(String fileId) {
        try {
            SltConfigFile f = requireFile(fileId);
            File file = resolve(f);
            if (!file.isFile()) {
                return AjaxResult.error(msg("web.config.file-missing",
                        "配置文件不存在，请先启动一次插件生成默认配置: {0}", file.getPath()));
            }
            return AjaxResult.success(ConfigUtil.toMap(PlatformYaml.load(file)));
        } catch (Throwable t) {
            return AjaxResult.error(msg("web.config.load-failed", "配置读取失败：{0}", t.getMessage()));
        }
    }

    @Override
    public AjaxResult save(String fileId, Map<String, Object> data) {
        try {
            SltConfigFile f = requireFile(fileId);
            File file = resolve(f);
            if (!file.isFile()) {
                return AjaxResult.error(msg("web.config.file-missing",
                        "配置文件不存在，请先启动一次插件生成默认配置: {0}", file.getPath()));
            }
            if (data == null) {
                return AjaxResult.error(msg("web.config.empty", "配置内容为空"));
            }
            PlatformYaml.save(ConfigUtil.toYaml(data), file);
            SltConfigSaveVo resp = SltConfigSaveVo.of(f.getFile(),
                    msg("web.config.saved",
                            "已保存。执行 /{0} reload 热重载生效（部分存储/后端项需重启服务器）",
                            Constants.COMMAND_ADMIN));
            return AjaxResult.success(resp);
        } catch (Throwable t) {
            return AjaxResult.error(msg("web.config.save-failed", "配置保存失败：{0}", t.getMessage()));
        }
    }

    // ===== 内部 =====

    private static SltConfigFile requireFile(String fileId) {
        SltConfigFile f = SltConfigFile.byId(fileId);
        if (f == null) {
            throw new IllegalArgumentException("未知配置文件 id: " + fileId);
        }
        return f;
    }

    /** owner 插件自己的数据目录下解析目标文件。 */
    private File resolve(SltConfigFile f) {
        if (plugin == null) {
            throw new IllegalStateException("owner 插件实例未注入");
        }
        return new File(plugin.getDataFolder(), f.getFile());
    }
}
