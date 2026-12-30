package com.kmu.cs.interceptor;

import com.opensymphony.xwork2.ActionInvocation;
import com.opensymphony.xwork2.ActionSupport;
import org.apache.struts2.interceptor.TokenSessionStoreInterceptor;

/**
 * 防重复提交：在 Struts 自带 tokenSession 的基础上，令牌缺失或已失效时给出中文提示。
 *
 * 为什么要包一层：自带的 TokenSessionStoreInterceptor 在令牌无效时只返回 invalid.token，不往 Action 里加错误信息，
 * 页面回到表单却看不出原因。这里补一条 actionError（文字在 messages.properties 的 struts.messages.invalid.token）。
 * 同一令牌的重复提交（连点两次、刷新重发）不走这里：父类直接返回第一次执行的结果，Action 不会再执行一遍。
 */
public class TokenSessionInterceptor extends TokenSessionStoreInterceptor {

    @Override
    protected String handleInvalidToken(ActionInvocation invocation) throws Exception {
        String result = super.handleInvalidToken(invocation);
        if (INVALID_TOKEN_CODE.equals(result) && invocation.getAction() instanceof ActionSupport) {
            ActionSupport action = (ActionSupport) invocation.getAction();
            action.addActionError(action.getText("struts.messages.invalid.token"));
        }
        return result;
    }
}
