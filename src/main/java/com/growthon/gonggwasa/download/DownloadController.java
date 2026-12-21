package com.growthon.gonggwasa.download;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Helper 설치 파일 배포(공개). 설치 파일은 서버의 `app.downloads.dir` 폴더에 두고, 이 컨트롤러가 목록·내려받기·설치 안내 페이지를 제공한다.
 * 웹(프론트)이 배포되기 전에도 이 주소만으로 Helper를 받을 수 있다.
 *
 * <p>파일 이름 규칙: `GonggwasaHelper-<버전>-mac-<arm64|x64>.<확장자>`, `GonggwasaHelper-<버전>-win-x64.<확장자>`.
 * 폴더 바로 아래의 파일만 열고(하위 경로·`..` 불가) 이름은 안전한 문자만 허용한다.
 */
@RestController
public class DownloadController {
    private static final Pattern SAFE_NAME = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{0,119}$");
    private static final Pattern PLATFORM = Pattern.compile("-(mac|win)-([A-Za-z0-9_]+)\\.");

    public record DownloadItem(String file, String platform, String arch, long size, String sha256, String url) {}

    private final Path dir;
    private final Map<String, String> sha = new ConcurrentHashMap<>();
    private final String webUrl;

    public DownloadController(@Value("${app.downloads.dir:./downloads}") String dir, @Value("${app.web.url:}") String webUrl) {
        this.dir = Path.of(dir).toAbsolutePath().normalize();
        this.webUrl = webUrl == null ? "" : webUrl.trim();
    }

    @GetMapping("/api/downloads")
    public List<DownloadItem> list(HttpServletRequest req) throws IOException {
        return items(ServletUriComponentsBuilder.fromContextPath(req).build().toUriString());
    }

    List<DownloadItem> items(String base) throws IOException {
        List<DownloadItem> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) return out;
        // 내려받기 주소: 설정된 웹 주소(HTTPS, 웹이 /downloads를 서버로 중계)를 우선한다. 웹을 거쳐 들어온 요청은 Host에 포트가 빠져
        // 요청 주소로 만들면 엉뚱한 포트(80)를 가리키고, HTTPS 화면에서 http 링크는 브라우저가 막기도 한다.
        String web = webUrl.replaceAll("/+$", "");
        String fileBase = SAFE_BASE.matcher(web).matches() ? web : base;
        try (var s = Files.list(dir)) {
            for (Path p : (Iterable<Path>) s::iterator) {
                String name = p.getFileName().toString();
                var m = PLATFORM.matcher(name);
                if (!Files.isRegularFile(p) || !SAFE_NAME.matcher(name).matches() || !m.find()) continue;
                out.add(new DownloadItem(name, m.group(1).equals("mac") ? "MACOS" : "WINDOWS", m.group(2), Files.size(p), checksum(p), fileBase + "/downloads/" + name));
            }
        }
        out.sort(Comparator.comparing(DownloadItem::platform).thenComparing(DownloadItem::arch).thenComparing(DownloadItem::file));
        return out;
    }

    /** SHA-256은 파일이 바뀌지 않는 동안 한 번만 계산한다. */
    private String checksum(Path p) throws IOException {
        String key = p.getFileName() + "|" + Files.size(p) + "|" + Files.getLastModifiedTime(p).toMillis();
        String cached = sha.get(key);
        if (cached != null) return cached;
        try (var in = Files.newInputStream(p)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[1 << 16];
            for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
            String hex = HexFormat.of().formatHex(md.digest());
            sha.put(key, hex);
            return hex;
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @GetMapping("/downloads/{filename}")
    public ResponseEntity<Resource> download(@PathVariable String filename) {
        if (!SAFE_NAME.matcher(filename).matches()) return ResponseEntity.notFound().build();
        Path p = dir.resolve(filename).normalize();
        if (!p.startsWith(dir) || !p.getParent().equals(dir) || !Files.isRegularFile(p)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .cacheControl(CacheControl.noCache())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new FileSystemResource(p));
    }

    // ---- 설치 안내 페이지 ----

    @GetMapping(value = "/install", produces = "text/html;charset=UTF-8")
    public ResponseEntity<String> install(HttpServletRequest req) throws IOException {
        String base = ServletUriComponentsBuilder.fromContextPath(req).build().toUriString();
        return ResponseEntity.ok().header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'")
                .body(InstallPage.render(base, items(base), webUrl));
    }

    private static final Pattern SAFE_BASE = Pattern.compile("^https?://[A-Za-z0-9.:-]+$");

    /** macOS 한 줄 설치 스크립트. 파일 목록·해시는 (가능하면) HTTPS 웹 주소의 /api/downloads에서 받게 한다. */
    @GetMapping(value = "/install.sh", produces = "text/plain;charset=UTF-8")
    public ResponseEntity<String> installScript(HttpServletRequest req) {
        String base = ServletUriComponentsBuilder.fromContextPath(req).build().toUriString();
        String web = webUrl.replaceAll("/+$", "");
        String api = SAFE_BASE.matcher(web).matches() ? web : base;
        if (!SAFE_BASE.matcher(api).matches()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noCache())
                .body(InstallScript.render(api));
    }

    /** Windows 한 줄 설치 스크립트(PowerShell). */
    @GetMapping(value = "/install.ps1", produces = "text/plain;charset=UTF-8")
    public ResponseEntity<String> installPowerShell(HttpServletRequest req) {
        String base = ServletUriComponentsBuilder.fromContextPath(req).build().toUriString();
        String web = webUrl.replaceAll("/+$", "");
        String api = SAFE_BASE.matcher(web).matches() ? web : base;
        if (!SAFE_BASE.matcher(api).matches()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noCache())
                .body(InstallScript.renderPowerShell(api));
    }

    static String esc(String s) { return HtmlUtils.htmlEscape(s); }
}
