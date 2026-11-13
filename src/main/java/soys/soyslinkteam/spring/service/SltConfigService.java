package soys.soyslinkteam.spring.service;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;

import java.util.Map;

/**
 * 配置文件可视化编辑服务接口。
 */
public interface SltConfigService {

    /** 可编辑配置文件清单。 */
    AjaxResult list();

    /** 读取指定配置文件的全部内容（Map 投影）。 */
    AjaxResult load(String fileId);

    /** 全量写回指定配置文件。 */
    AjaxResult save(String fileId, Map<String, Object> data);
}
