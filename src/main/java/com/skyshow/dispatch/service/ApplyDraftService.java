package com.skyshow.dispatch.service;

import com.skyshow.dispatch.common.BusinessException;
import com.skyshow.dispatch.common.InputLimits;
import com.skyshow.dispatch.dto.h5.H5ApplyDraftSaveRequest;
import com.skyshow.dispatch.dto.h5.H5ApplyDraftVO;
import com.skyshow.dispatch.entity.ApplyDraft;
import com.skyshow.dispatch.repository.ApplyDraftRepository;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;

/**
 * H5 申请单草稿：每用户一份，登录后跨设备恢复。
 *
 * <p><b>职责边界很窄</b>：只做「原样存取」。草稿是申请单全量状态的 JSON 镜像（场地、规模、
 * 判定单、报价快照、确认留痕……），结构随 H5 页面迭代演进，服务端<b>不解读、不校验语义</b>——
 * 一旦在这里解析字段并校验，H5 每加一个步骤后端就要跟一次，而且会把「旧草稿缺新字段」
 * 变成保存失败（线上真实场景：用户隔了一周回来续填，页面已经加过字段）。
 *
 * <p>唯一拦的是<b>长度与空值</b>：空 payload 落库没意义（等于「有草稿但什么都没有」，
 * 反而会覆盖掉本地可用的那份）；超长见 {@link InputLimits#APPLY_DRAFT_PAYLOAD}。
 *
 * <p><b>覆盖式而不是合并</b>：草稿永远是「当前这一份」，多份并存会让恢复时出现
 * 「该用哪一份」的仲裁问题，而这个问题在服务端无法回答（前端才知道用户最后停在哪一步）。
 */
@Service
public class ApplyDraftService {

    /** 展示给前端的最后保存时间格式，与 H5 文档示例一致 */
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ApplyDraftRepository applyDraftRepository;

    public ApplyDraftService(ApplyDraftRepository applyDraftRepository) {
        this.applyDraftRepository = applyDraftRepository;
    }

    /**
     * 保存（覆盖）当前用户的草稿。
     *
     * @throws BusinessException 400 请求体缺失 / payload 不是字符串 / payload 为空 / 超长
     */
    public void save(Long userId, H5ApplyDraftSaveRequest request) {
        if (request == null) {
            throw new BusinessException(400, "请求体不能为空");
        }
        // 只接受 JSON 文本字符串：数字/对象/数组/布尔一律拒绝。
        // 若这里按 String 宽松接收，Jackson 会把 {"payload":123} 转成 "123" 存进去，
        // 用户有效草稿被覆盖成非法 JSON，而下次恢复时前端判定「不是对象」静默放弃 ——
        // 表现为「草稿莫名丢失」且服务端毫无报错。类型检查是信封层的事，不涉及解读草稿内容。
        if (!(request.payload() instanceof String rawPayload)) {
            throw new BusinessException(400, "payload 必须是 JSON 文本字符串");
        }
        String payload = InputLimits.require(
                rawPayload, InputLimits.APPLY_DRAFT_PAYLOAD, "草稿内容");
        applyDraftRepository.upsert(userId, payload);
    }

    /**
     * 读当前用户的草稿。
     *
     * @return 没有草稿时返回 {@code null}（H5 视为正常情况、保留本地草稿，不算错误）
     */
    public H5ApplyDraftVO find(Long userId) {
        ApplyDraft draft = applyDraftRepository.findByUserId(userId).orElse(null);
        if (draft == null) {
            return null;
        }
        String updatedAt = draft.getUpdatedAt() == null ? null : draft.getUpdatedAt().format(TS_FMT);
        return new H5ApplyDraftVO(draft.getPayload(), updatedAt);
    }

    /**
     * 删除当前用户的草稿（幂等）。
     *
     * <p>只在用户主动放弃时调用：重新申请、退出登录、首页开新单。
     * 单纯关页面不删 —— 那正是「下次回来接着填」的场景。
     */
    public void delete(Long userId) {
        applyDraftRepository.deleteByUserId(userId);
    }
}