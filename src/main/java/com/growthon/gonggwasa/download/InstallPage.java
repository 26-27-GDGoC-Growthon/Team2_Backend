package com.growthon.gonggwasa.download;

import com.growthon.gonggwasa.download.DownloadController.DownloadItem;
import java.util.List;
import java.util.Locale;

/** Helper 설치 안내 페이지(서버가 직접 만드는 정적 HTML, 스크립트 없음). */
final class InstallPage {
    private InstallPage() {}

    /** 한 줄 설치 명령의 주소: 가능하면 HTTPS 웹 주소, 아니면 서버 주소. */
    private static String installBase(String webUrl, String serverUrl) {
        String w = webUrl == null ? "" : webUrl.replaceAll("/+$", "");
        return DownloadController.esc(w.matches("^https?://[A-Za-z0-9.:-]+$") ? w : serverUrl);
    }

    static String render(String serverUrl, List<DownloadItem> items, String webUrl) {
        StringBuilder sb = new StringBuilder("""
                <!doctype html><html lang="ko"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
                <title>공과사 Helper 설치</title><style>
                :root{--g:#2f7d50;--z9:#14231a;--z7:#36473c;--z5:#6b7c71;--z3:#cfdad3;--z2:#e1e9e4;--z1:#eff4f1}
                *{box-sizing:border-box}body{margin:0;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI','Malgun Gothic','Apple SD Gothic Neo',sans-serif;color:var(--z9);line-height:1.6}
                header{padding:24px 40px;border-bottom:1px solid var(--z2);font-weight:700;letter-spacing:-.02em}
                main{max-width:760px;margin:0 auto;padding:48px 24px 80px}h1{font-size:30px;letter-spacing:-.025em;line-height:1.3;margin:0}
                h2{font-size:20px;margin:48px 0 12px;letter-spacing:-.02em}.lead{color:var(--z7);margin:12px 0 0}
                .cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:16px;margin-top:28px}
                .card{border:1px solid var(--z2);border-radius:12px;padding:20px}.card h3{margin:0 0 4px;font-size:17px}.meta{color:var(--z5);font-size:13px;margin:0 0 14px;word-break:break-all}
                .btn{display:block;text-align:center;padding:12px 16px;border-radius:8px;background:var(--g);color:#fff;text-decoration:none;font-weight:600}
                .btn.off{background:var(--z1);color:var(--z5);border:1px dashed var(--z3)}.btn+.btn{margin-top:8px}
                code{background:var(--z1);padding:2px 6px;border-radius:4px;font-size:.92em;word-break:break-all}
                ol{padding-left:22px;color:var(--z7)}li{margin:10px 0}.note{background:var(--z1);border-radius:8px;padding:14px 16px;color:var(--z7);font-size:14px;margin-top:16px}
                .facts{color:var(--z7);padding-left:20px;margin:14px 0 0;font-size:14px}.facts li{margin:4px 0}
                h3{font-size:16px}.os{border:1px solid var(--z2);border-radius:12px;padding:16px 20px;margin:12px 0}.os h3{margin:0 0 4px}
                details{margin:16px 0;border:1px solid var(--z2);border-radius:12px;padding:14px 20px;color:var(--z7)}summary{cursor:pointer;font-weight:600;color:var(--z9)}
                ul{padding-left:22px;color:var(--z7)}
                </style></head><body><header>공과사</header><main>
                <h1>공과사 Helper 설치</h1>
                <p class="lead">공부하는 동안 쓰는 프로그램을 보고 딴짓을 알려 주는 PC 프로그램이에요.</p>
                <ul class="facts">
                <li>기록하는 것은 <b>프로그램 이름과 사용 시간</b>뿐이에요. 화면과 입력 내용은 수집하지 않아요.</li>
                <li>가입할 때 동의한 경우에만 프로그램 이름을 AI에 보내 공부인지 판단해요. 애매할 때는 보고 있는 페이지의 제목도 보내지만 저장하지 않아요.</li>
                </ul>
                <h2>1. 내려받기</h2>
                <div class="cards">
                """);
        card(sb, "macOS", "MACOS", items, "macOS 13 이상");
        card(sb, "Windows", "WINDOWS", items, "Windows 10 이상 · 64비트");
        sb.append("</div>");
        if (items.isEmpty()) {
            sb.append("<p class=\"note\">설치 파일이 아직 올라오지 않았어요. 서버의 다운로드 폴더에 파일이 올라오면 이 페이지에 바로 나타나요.</p>");
        }
        String server = DownloadController.esc(serverUrl);
        String base = installBase(webUrl, serverUrl);
        boolean webOk = webUrl != null && webUrl.matches("^https?://[A-Za-z0-9._~:/?#\\[\\]@!$'()*+,;=%-]+$");
        String devices = webOk
                ? "<a href=\"" + DownloadController.esc(webUrl) + "/devices\">공과사 웹의 기기 연결 화면</a>"
                : "공과사 웹의 기기 연결 화면";
        sb.append("<h2>2. 설치하기</h2>")
          .append("<div class=\"os\"><h3>macOS</h3><ol>")
          .append("<li>받은 <code>.dmg</code>를 열고 <b>GonggwasaHelper를 Applications 폴더로 끌어다 놓아요.</b></li>")
          .append("<li>처음 열 때 \"인터넷에서 내려받은 앱\"이라는 확인 창이 나오면 <b>열기</b>를 눌러요. 한 번만 하면 돼요.</li>")
          .append("<li>\"Chrome을 제어하려고 합니다\"가 뜨면 <b>허용</b>을 눌러요. Chrome에서 보는 사이트 이름을 읽는 데 필요해요.</li>")
          .append("<li><b>시스템 설정 › 알림</b>에서 GonggwasaHelper 알림을 켜 주세요.</li></ol></div>")
          .append("<div class=\"os\"><h3>Windows</h3><ol>")
          .append("<li>받은 <code>.exe</code>를 <b>더블클릭</b>하면 바로 설치되고 Helper가 실행돼요.</li>")
          .append("<li>\"Windows의 PC 보호\" 창이 나오면 <b>추가 정보 › 실행</b>을 눌러요.</li></ol></div>")
          .append("<details><summary>터미널로 한 번에 설치하기 (선택)</summary>")
          .append("<p>경고 창 없이 설치하고 바로 실행해요.</p>")
          .append("<p><b>macOS</b> · 터미널에 붙여 넣기<br><code>curl -fsSL ").append(base).append("/install.sh | bash</code></p>")
          .append("<p><b>Windows</b> · PowerShell에 붙여 넣기<br><code>irm ").append(base).append("/install.ps1 | iex</code></p></details>")
          .append("<h2>3. 연결하기</h2><ol>")
          .append("<li>Helper 창에서 <b>서버 주소</b>가 <code>").append(server).append("</code>인지 확인해요.</li>")
          .append("<li>").append(devices).append("에서 <b>연결 코드</b>를 만들어 Helper 창의 \"연결 코드\" 칸에 입력해요. 코드는 10분 동안, 한 번만 쓸 수 있어요.</li>")
          .append("<li>휴대폰도 쓰려면(선택) 같은 화면의 <b>QR 코드</b>를 휴대폰 카메라로 스캔해요. 로그인이나 코드 입력은 필요 없어요.</li>")
          .append("<li>이제 웹에서 공부를 시작하면 Helper가 자동으로 지켜보고, 끝내면 멈춰요. 창을 닫아도 트레이(메뉴 막대)에서 계속 실행돼요.</li></ol>")
          .append("<h2>연결이 안 될 때</h2><ul>")
          .append("<li><b>\"서버에 연결할 수 없어요\"</b> · 인터넷 연결과 방화벽을 확인하고, Helper의 서버 주소가 <code>").append(server).append("</code>인지 확인해요.</li>")
          .append("<li><b>\"코드가 올바르지 않거나 만료됐어요\"</b> · 웹에서 새 코드를 만들어 다시 입력해요.</li></ul>")
          .append("</main></body></html>");
        return sb.toString();
    }

    private static void card(StringBuilder sb, String title, String platform, List<DownloadItem> items, String requirement) {
        List<DownloadItem> mine = items.stream().filter(i -> i.platform().equals(platform)).toList();
        sb.append("<section class=\"card\" aria-label=\"").append(title).append("\"><h3>").append(title).append("</h3><p class=\"meta\">").append(requirement).append("</p>");
        if (mine.isEmpty()) {
            sb.append("<span class=\"btn off\" aria-disabled=\"true\">").append(title).append("용은 아직 준비 중이에요</span>");
        }
        for (DownloadItem i : mine) {
            String label = platform.equals("MACOS")
                    ? (i.arch().equals("arm64") ? "Apple Silicon (M1~M5)" : "Intel Mac")
                    : "64비트(x64)";
            sb.append("<a class=\"btn\" href=\"").append(DownloadController.esc(i.url())).append("\" download>").append(DownloadController.esc(label)).append(" 내려받기 · ")
              .append(String.format(Locale.ROOT, "%.0f MB", i.size() / 1048576.0)).append("</a>");
        }
        sb.append("</section>");
    }
}
