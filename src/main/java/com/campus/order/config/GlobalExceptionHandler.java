package com.campus.order.config;

import com.campus.order.common.BizException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URI;

/**
 * 全局异常处理：
 * 1）业务异常（BizException）不抛 500，而是回到来源页并弹出提示；
 * 2）其他未预期异常统一渲染 error.html，避免直接暴露堆栈。
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public String handleBiz(BizException e, HttpServletRequest request, RedirectAttributes ra) {
        ra.addFlashAttribute("err", e.getMessage());
        String referer = request.getHeader("Referer");
        String back = "/";
        if (referer != null && !referer.isBlank()) {
            try {
                URI uri = URI.create(referer);
                String path = uri.getPath();
                if (path != null && path.startsWith("/")) {
                    back = path + (uri.getQuery() == null ? "" : "?" + uri.getQuery());
                }
            } catch (Exception ignored) {
                back = "/";
            }
        }
        return "redirect:" + back;
    }

    /** 兜底：记录日志并渲染错误页（返回视图而不是 Map，避免消息转换器报错） */
    @ExceptionHandler(Exception.class)
    public ModelAndView handleOther(Exception e) {
        log.error("未预期异常：{}", e.getMessage(), e);
        ModelAndView mv = new ModelAndView("error");
        mv.addObject("msg", "系统开小差了，请稍后重试或返回首页。");
        return mv;
    }
}
