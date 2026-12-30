package com.kmu.cs.action;

import com.kmu.cs.entity.ChatSession;
import com.kmu.cs.entity.Ticket;
import com.kmu.cs.service.ServiceFactory;
import com.kmu.cs.util.BizException;
import com.kmu.cs.util.Dict;
import com.opensymphony.xwork2.ModelDriven;
import com.opensymphony.xwork2.validator.annotations.FieldExpressionValidator;
import com.opensymphony.xwork2.validator.annotations.RequiredStringValidator;
import com.opensymphony.xwork2.validator.annotations.StringLengthFieldValidator;
import com.opensymphony.xwork2.validator.annotations.Validations;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 用户提交工单 —— 参数接收方式三：ModelDriven&lt;Ticket&gt;（对应课堂 01_strutsParams/login2.jsp）。
 * modelDriven 拦截器把 getModel() 返回的 Ticket 压到值栈栈顶，
 * 表单字段直接写 title / content / category / priority / sessionId（不用加 "ticket." 前缀）。
 *   /user/ticketNew.action  → method="input" 显示表单（可带 ?sid= 关联 AI 对话）
 *   /user/ticketSave.action → execute 提交，成功后 redirectAction 到工单详情
 *
 * 输入校验用「注解式」声明（和注册页的 XML 声明式校验对照，课程两种写法各演示一处）：
 *   execute() 上的 @Validations 只在执行 execute 时生效；input() 在 validation 拦截器的 excludeMethods 里，打开表单不会报错。
 *   ModelDriven 时 Ticket 在值栈栈顶，所以 fieldName 直接写 title / content，不加 "ticket." 前缀。
 *   校验失败 → workflow 拦截器返回 input → 回到表单，字段下方用 &lt;s:fielderror&gt; 显示。
 *   TicketServiceImpl.doCreate 里保留同样的检查作为兜底：Service 也会被 WebSocket、客服建单等非表单入口调用，
 *   不能只靠控制层校验。
 */
public class TicketCreateAction extends BaseAction implements ModelDriven<Ticket> {

    /** 模型对象必须自己 new 出来 */
    private final Ticket ticket = new Ticket();
    private Long sid;
    private ChatSession fromSession;
    private Long newId;

    @Override
    public Ticket getModel() {
        return ticket;
    }

    @Override
    public String input() {
        fromSession = ownSession(sid);
        if (fromSession != null && blank(ticket.getTitle())) ticket.setTitle(fromSession.getTitle());
        return INPUT;
    }

    @Override
    @Validations(
            requiredStrings = @RequiredStringValidator(fieldName = "title", message = "请填写问题标题"),
            stringLengthFields = {
                    @StringLengthFieldValidator(fieldName = "title", maxLength = "100", message = "标题不能超过 ${maxLength} 个字"),
                    @StringLengthFieldValidator(fieldName = "content", maxLength = "2000", trim = false,
                            message = "问题描述不能超过 ${maxLength} 个字")
            },
            fieldExpressions = {
                    // 下拉框之外的值（篡改表单）直接拒绝，而不是悄悄忽略
                    @FieldExpressionValidator(fieldName = "category",
                            expression = "category == null || category == '' || categories.contains(category)",
                            message = "问题分类不正确，请从下拉框中选择"),
                    @FieldExpressionValidator(fieldName = "priority",
                            expression = "priority == null || priority == '' || priorities.containsKey(priority)",
                            message = "紧急程度不正确，请从下拉框中选择")
            })
    public String execute() {
        // 只取表单里允许填写的字段，避免通过参数篡改 status / userId 等属性
        Ticket in = new Ticket();
        in.setTitle(trim(ticket.getTitle()));
        in.setContent(trim(ticket.getContent()));
        in.setCategory(blank(ticket.getCategory()) ? null : ticket.getCategory().trim());
        in.setPriority(blank(ticket.getPriority()) ? null : ticket.getPriority().trim());
        fromSession = ownSession(ticket.getSessionId());
        if (fromSession != null) in.setSessionId(fromSession.getId());
        try {
            Ticket t = ServiceFactory.ticket().create(in, me());
            newId = t.getId();
            flash("工单 " + t.getTicketNo() + " 提交成功，客服会尽快处理");
            return SUCCESS;
        } catch (BizException e) {
            addActionError(e.getMessage());
            return INPUT;
        }
    }

    private ChatSession ownSession(Long id) {
        if (id == null) return null;
        ChatSession s = ServiceFactory.chat().session(id);
        return s != null && s.getUserId().equals(me().getId()) ? s : null;
    }

    public void setSid(Long sid) { this.sid = sid; }
    public ChatSession getFromSession() { return fromSession; }
    public Long getNewId() { return newId; }
    public List<String> getCategories() { return Arrays.asList(Dict.TICKET_CATEGORIES); }
    public Map<String, String> getPriorities() { return Dict.PRIORITY; }
}
