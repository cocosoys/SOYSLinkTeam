package soys.soyslinkteam.spring.entity;

import soys.soyslinkteam.util.Messages;

/**
 * 队伍插件 ERP 可编辑的配置文件清单（数据目录 = plugins/SOYSLinkTeam/）。
 *
 * <p>数据驱动的唯一事实源：菜单、端点、文件解析全部从本枚举派生。
 * 当前仅开放 {@code config.yml}。新增可编辑文件只需在此加一项 + 加一个前端 .vue。</p>
 *
 * <p>显示名与描述走 language 的 {@code web.config.file.*}，
 * 枚举里的中文仅作为语言文件缺键时的兜底。</p>
 */
public enum SltConfigFile {

    CONFIG("config", "web.config.file.config", "核心配置", "config.yml",
            "通用设置、数据存储、占位符、指令、队伍语音等");

    private final String id;
    /** i18n 键前缀，完整键为 {@code <key>.name} / {@code <key>.desc}。 */
    private final String i18nKey;
    private final String defaultName;
    private final String file;
    private final String defaultDesc;

    SltConfigFile(String id, String i18nKey, String defaultName, String file, String defaultDesc) {
        this.id = id;
        this.i18nKey = i18nKey;
        this.defaultName = defaultName;
        this.file = file;
        this.defaultDesc = defaultDesc;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return Messages.t(i18nKey + ".name", defaultName);
    }

    public String getFile() {
        return file;
    }

    public String getDesc() {
        return Messages.t(i18nKey + ".desc", defaultDesc);
    }

    public static SltConfigFile byId(String id) {
        if (id == null) {
            return null;
        }
        for (SltConfigFile f : values()) {
            if (f.id.equals(id)) {
                return f;
            }
        }
        return null;
    }
}
