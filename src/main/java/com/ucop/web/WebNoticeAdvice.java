package com.ucop.web;

import javax.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class WebNoticeAdvice {
    @ModelAttribute("notice")
    public WebSupport.Notice notice(HttpSession session) {
        return WebSupport.consumeNotice(session);
    }
}
