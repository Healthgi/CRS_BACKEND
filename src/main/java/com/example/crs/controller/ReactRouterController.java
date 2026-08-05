package com.example.crs.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ReactRouterController {

    /**
     * Browser navigation only. Must not intercept PUT/PATCH/DELETE (e.g. {@code /api/...}) or those
     * requests get forwarded to {@code index.html} and static resources return 405.
     */
    @GetMapping(value = {
            "/{path:[^\\.]*}",
            "/**/{path:[^\\.]*}"
    })
    public String redirect() {
        return "forward:/index.html";
    }
}