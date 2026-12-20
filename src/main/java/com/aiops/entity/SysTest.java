package com.aiops.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class SysTest {

    private Long id;

    private String name;

    private LocalDateTime createTime;
}