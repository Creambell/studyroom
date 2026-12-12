package com.studyroom.post;

public enum Category {
    FREE("자유 이야기"), STUDY("스터디 모집"), QUESTION("질문 있어요");

    private final String label;

    Category(String label) { this.label = label; }
    public String getLabel() { return label; }
}

