package com.aiops.controller;

import com.aiops.entity.SysTest;
import com.aiops.mapper.SysTestMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class DbTestController {

    private final SysTestMapper sysTestMapper;

    public DbTestController(SysTestMapper sysTestMapper) {
        this.sysTestMapper = sysTestMapper;
    }

    @GetMapping("/db/test")
    public List<SysTest> test() {
        return sysTestMapper.selectList(null);
    }
}