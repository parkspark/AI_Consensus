package com.aidebate.controller;

import com.aidebate.model.ModelInfo;
import com.aidebate.service.PseudoModelService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 프론트의 "토론시킬 모델 선택 박스"가 사용할 모델 카탈로그 제공. */
@RestController
@RequestMapping("/api/models")
public class ModelController {

    private final PseudoModelService models;

    public ModelController(PseudoModelService models) {
        this.models = models;
    }

    @GetMapping
    public List<ModelInfo> list() {
        return models.catalog();
    }
}
