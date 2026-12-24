package com.growthon.gonggwasa.domain.content.service;

import java.util.Map;

/**
 * 공부 유형별 판단 기준. AI에게 프로그램 이름·페이지 제목을 판단시킬 때 이 문장을 함께 보낸다.
 * 항목은 공부(이름만으로 공부가 분명한 것) / 딴짓(이름만으로 딴짓이 분명한 것) / 애매함(이름만으로는 알 수 없어서 제목 등 내용으로 가리는 것)이다.
 * 기준을 바꾸면 서버 재시작으로 서버 쪽 판단 캐시가 비워진다(Helper의 기기 캐시는 남는다).
 */
final class StudyCriteria {
    private StudyCriteria() {}

    record Criteria(String label, String study, String distraction, String ambiguous, String fallback) {}

    /** 모든 유형에 붙는 공통 원칙. */
    static final String COMMON = """
            공통 원칙:
            - 지금 공부 목표와 관련 있으면 공부, 관련 없으면 딴짓입니다.
            - 프로그램·페이지가 공부와 관련 있는지 확신이 없으면 공부로 둡니다(공부 중인 사용자를 딴짓으로 잘못 모는 것이 더 나쁩니다).
            - 단, "이름만으로 알 수 없는 사이트"의 기본값(fallback)은 위 확신 원칙이 아니라 아래 "기본값" 규칙을 따릅니다.
            - 짧은 확인·검색은 딴짓으로 보지 않습니다. 플랫폼 이름만 보고 단정하지 않습니다.""";

    /** 기본 "기본값" 규칙: 제목을 못 읽을 때(동의하지 않음·제목 없음) 대신 쓰는 값. 오락 비중이 큰 곳은 딴짓, 정보·업무 성격은 공부. */
    private static final String FALLBACK_DEFAULT =
            "오락 비중이 큰 플랫폼(YouTube 등 영상, SNS)은 DISTRACTION, 정보·업무 성격의 사이트(검색, Q&A, 문서·블로그, 메신저)는 STUDY";

    private static final Criteria CUSTOM = new Criteria("직접 설정",
            "공부 목표와 직접 관련된 도구·자료(예: 목표가 \"영어 공부\"라면 영어 학습 앱, 영어 영상, 사전, 영어 기사)",
            "목표와 무관한 오락·소셜 미디어·쇼핑",
            "이름만으로 공부인지 알 수 없는 사이트는 모두 제목으로 가립니다. 공부 목표 문장이 기준입니다.",
            FALLBACK_DEFAULT);

    private static final Map<String, Criteria> BY_TYPE = Map.of(
            "PROGRAMMING", new Criteria("프로그래밍",
                    "코드 에디터·IDE, 터미널, 데이터베이스·API 도구, 코드 저장소(GitHub 등), 공식 문서, 개발 질문 사이트(Stack Overflow 등), 개발 블로그·기술 문서, 개발 강의",
                    "게임, 소셜 미디어, 오락 위주 스트리밍, 쇼핑, 웹툰",
                    "YouTube, 커뮤니티, 검색 엔진, 메신저, 뉴스 사이트. 제목이 개발·기술 주제면 공부, 아니면 딴짓입니다.",
                    FALLBACK_DEFAULT),
            "ONLINE_LECTURE", new Criteria("온라인 강의",
                    "강의 사이트(인프런, 부스트코스 등), 강의 영상, 필기·노트 앱, PDF 자료, 강의 관련 검색",
                    "게임, 소셜 미디어, 예능·드라마 스트리밍, 쇼핑",
                    "YouTube, 커뮤니티. 제목이 수강 중인 강의 주제와 같으면 공부입니다.",
                    // 예외: 강의를 영상으로 듣는 경우가 흔해서 영상 플랫폼도 공부로 둔다.
                    "영상 플랫폼(YouTube 등)은 STUDY(강의를 영상으로 듣는 경우가 흔함), SNS·커뮤니티·오락 사이트는 DISTRACTION"),
            "DOCUMENT_WRITING", new Criteria("문서 작성·과제",
                    "문서 편집기(워드, 한글, 구글 문서), 노트·정리 앱, 자료 조사용 검색과 논문·백과사전, 참고문헌 도구, 번역·맞춤법 도구",
                    "게임, 소셜 미디어, 스트리밍, 쇼핑",
                    "YouTube, 블로그, 뉴스, 커뮤니티. 과제 주제와 관련된 자료면 공부입니다.",
                    FALLBACK_DEFAULT),
            "EXAM_PREPARATION", new Criteria("시험 공부",
                    "문제집·기출 사이트, 암기 앱(Anki 등), 강의 영상, PDF·노트, 인터넷 강의",
                    "게임, 소셜 미디어, 스트리밍, 쇼핑, 웹툰",
                    "YouTube, 커뮤니티. 시험 과목과 관련되지 않으면 딴짓입니다. 시험 공부는 평소보다 엄격하게 봅니다.",
                    FALLBACK_DEFAULT),
            "READING", new Criteria("종이책 공부",
                    "책을 보는 동안 컴퓨터에서 쓰는 사전, 계산기, 타이머, 노트 앱, 책 내용 관련 검색(짧게 쓰는 것이 정상입니다)",
                    "컴퓨터로 오래 하는 대부분의 일(게임, 소셜 미디어, 스트리밍, 쇼핑)",
                    "YouTube, 검색. 책 주제와 관련된 내용이면 공부입니다.",
                    FALLBACK_DEFAULT));

    static Criteria of(String studyType) {
        return studyType == null ? CUSTOM : BY_TYPE.getOrDefault(studyType, CUSTOM);
    }

    /** AI에게 보내는 "공부 유형 + 기준" 블록. */
    static String describe(String studyType) {
        Criteria c = of(studyType);
        return "공부 유형: " + c.label() + "\n공부 유형 기준:\n- 공부: " + c.study() + "\n- 딴짓: " + c.distraction()
                + "\n- 애매함(이름만으로 알 수 없어 제목 등 내용으로 가림): " + c.ambiguous()
                + "\n- 기본값(fallback, 애매한 사이트의 제목을 알 수 없을 때 대신 쓰는 값): " + c.fallback() + "\n" + COMMON;
    }
}
