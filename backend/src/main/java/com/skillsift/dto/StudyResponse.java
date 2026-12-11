package com.skillsift.dto;

import java.util.List;

public class StudyResponse {

    private String ref;
    private String body;
    private String code;
    private List<String> followUps;
    private String model;

    public StudyResponse() {}

    public StudyResponse(String ref, String body, String code, List<String> followUps, String model) {
        this.ref = ref;
        this.body = body;
        this.code = code;
        this.followUps = followUps;
        this.model = model;
    }

    public String getRef() { return ref; }
    public void setRef(String ref) { this.ref = ref; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public List<String> getFollowUps() { return followUps; }
    public void setFollowUps(List<String> followUps) { this.followUps = followUps; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
}
