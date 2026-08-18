package com.example.newsagent.dto;

import java.util.List;

public record AnalysisResponse(String result, List<EvidenceDto> evidence, boolean inference) { }
