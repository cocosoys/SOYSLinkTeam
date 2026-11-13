package soys.soyslinkteam.spring.entity;

/**
 * 队伍插件 ERP 可编辑的配置文件清单（数据目录 = plugins/SOYSLinkTeam/）。
 *
 * <p>数据驱动的唯一事实源：菜单、端点、文件解析全部从本枚举派生。
 * 当前仅开放 {@code config.yml}。新增可编辑文件只需在此加一项 + 加一个前端 .vue。</p>
 *
 * <p>修改保存后执行 /teamadmin reload 热重载（部分存储/后端项需重启服务器）。</p>
 */
public enum SltConfigFile {

    CONFIG("config", "核心配置", "config.yml",
            "通用设置、数据存储、占位符、指令、队伍语音等");

    private final String id;
    private final String name;
    private final String file;
    private final String desc;

    SltConfigFile(String id, String name, String file, String desc) {
        this.id = id;
        this.name = name;
        this.file = file;
        this.desc = desc;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getFile() {
        return file;
    }

    public String getDesc() {
        return desc;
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
