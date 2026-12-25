package com.bootfather.module.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.bootfather.core.framework.api.ApiResponse;
import com.bootfather.core.framework.web.guard.OperationLog;
import com.bootfather.module.attendance.service.ForbiddenException;

import com.bootfather.module.attendance.domain.Approval;
import com.bootfather.module.attendance.service.ApprovalService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 审批申请接口（WarmFlow 引擎驱动）。
 * 提交/审批/驳回/撤销的操作日志由 @OperationLog 切面记录；
 * 业务副作用（请假扣余额、补卡写回）由 AttendanceFlowListener 在流程完成时执行。
 */
@RestController
@RequestMapping("/api/v1/plugins/attendance/approvals")
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(prefix = "bootfather.plugins.attendance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ApprovalController {
    private final ApprovalService service;

    ApprovalController(ApprovalService service) { this.service = service; }

    /** 提交申请：{type, subType, startTime, endTime, durationHours, reason, makeupDate?, punchTime?} */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping
        public ApiResponse<Approval> submit(@RequestBody Approval input) {
        return ApiResponse.ok(service.submit(input));
    }

    /** 列表：scope=mine（我的）| pending（待我审批）| all（全部，HR/ADMIN；部门负责人看本部门+自己的）。
     * month 可选（YYYY-MM）：按申请的起止月份筛选（补卡的起止时间就是补卡时间）。 */
    @SaCheckPermission("attendance:approval:read")
    @GetMapping
    public ApiResponse<Page<Approval>> list(@RequestParam(value = "scope", defaultValue = "mine") String scope,
                               @RequestParam(value = "page", defaultValue = "1") long page,
                               @RequestParam(value = "size", defaultValue = "10") long size,
                               @RequestParam(value = "month", required = false) String month) {
        return ApiResponse.ok(service.list(scope, page, size, month));
    }

    /** 详情：申请单 + WarmFlow 历史任务时间线。 */
    @SaCheckPermission("attendance:approval:read")
    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("id") Long id) {
        return ApiResponse.ok(service.detail(id));
    }

    /** 批准当前环节（taskId 可选：并行分支下指定要批的待办）。 */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/approve")
        public ApiResponse<Approval> approve(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, String> body) {
        String comment = body == null ? null : body.get("comment");
        Long taskId = body == null || body.get("taskId") == null ? null : Long.valueOf(body.get("taskId"));
        return ApiResponse.ok(service.approve(id, comment, taskId));
    }

    /** 驳回：任一步驳回即结束流程（taskId 可选：并行分支下指定要驳的待办）。 */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/reject")
        public ApiResponse<Approval> reject(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, String> body) {
        String comment = body == null ? null : body.get("comment");
        Long taskId = body == null || body.get("taskId") == null ? null : Long.valueOf(body.get("taskId"));
        return ApiResponse.ok(service.reject(id, comment, taskId));
    }

    /** 办理：办理人节点由办理人提交业务动作，流程继续（taskId 可选）。 */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/handle")
        public ApiResponse<Approval> handle(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, String> body) {
        String comment = body == null ? null : body.get("comment");
        Long taskId = body == null || body.get("taskId") == null ? null : Long.valueOf(body.get("taskId"));
        return ApiResponse.ok(service.handle(id, comment, taskId));
    }

    /** 撤销：仅申请人本人在待审批时可撤销。 */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/cancel")
        public ApiResponse<Approval> cancel(@PathVariable("id") Long id) {
        return ApiResponse.ok(service.cancel(id));
    }

    /** 转交：当前办理人把待办转给另一人（{toUserId, comment, taskId?}）。 */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/transfer")
        public ApiResponse<Map<String, Object>> transfer(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, Object> body) {
        Long taskId = body == null ? null : longOf(body, "taskId");
        Long toUserId = body == null ? null : longOf(body, "toUserId");
        String comment = body == null ? null : strOf(body, "comment");
        return ApiResponse.ok(service.transfer(id, taskId, toUserId, comment));
    }

    /** 加签：当前办理人增加办理人（{userIds: [], comment, taskId?}）。 */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/add-sign")
        public ApiResponse<Map<String, Object>> addSign(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, Object> body) {
        Long taskId = body == null ? null : longOf(body, "taskId");
        String comment = body == null ? null : strOf(body, "comment");
        java.util.List<Long> userIds = new java.util.ArrayList<>();
        if (body != null && body.get("userIds") instanceof java.util.List<?> list) {
            for (Object o : list) {
                if (o != null) userIds.add(Long.valueOf(String.valueOf(o)));
            }
        }
        return ApiResponse.ok(service.addSign(id, taskId, userIds, comment));
    }

    /** 退回：当前办理人把申请退回指定节点重走（{targetNodeCode, comment, taskId?}；未指定目标则退回上一环节）。 */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/return")
        public ApiResponse<Map<String, Object>> returnToNode(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, Object> body) {
        Long taskId = body == null ? null : longOf(body, "taskId");
        String targetNodeCode = body == null ? null : strOf(body, "targetNodeCode");
        String comment = body == null ? null : strOf(body, "comment");
        return ApiResponse.ok(service.returnToNode(id, taskId, targetNodeCode, comment));
    }

    /** 评论：在申请单上留言（{comment}）。 */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/comment")
    public ApiResponse<Map<String, Object>> addComment(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, Object> body) {
        String comment = body == null ? null : strOf(body, "comment");
        return ApiResponse.ok(service.addComment(id, comment));
    }

    /** 存草稿：只建申请单，不启动流程实例。 */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/draft")
    public ApiResponse<Approval> saveDraft(@RequestBody Approval input) {
        return ApiResponse.ok(service.saveDraft(input));
    }

    /** 提交草稿：按草稿内容启动流程实例。 */
    @SaCheckPermission("attendance:approval:write")
    @OperationLog(module = "ATTENDANCE", action = "WRITE", description = "考勤审批相关写操作")
    @PostMapping("/{id}/submit-draft")
        public ApiResponse<Approval> submitDraft(@PathVariable("id") Long id) {
        return ApiResponse.ok(service.submitDraft(id));
    }

    private static Long longOf(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : Long.valueOf(String.valueOf(v));
    }

    private static String strOf(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : String.valueOf(v);
    }
}
