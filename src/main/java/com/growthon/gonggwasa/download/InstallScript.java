package com.growthon.gonggwasa.download;

/**
 * macOS용 한 줄 설치 스크립트(`curl -fsSL <웹 주소>/install.sh | bash`).
 * 브라우저로 내려받은 앱에만 붙는 "격리(quarantine)" 표시 때문에 서명되지 않은 앱이 "열지 않음" 경고에 막히는데,
 * 이 스크립트는 터미널(curl)로 설치 파일을 받아 SHA-256을 확인한 뒤 /Applications에 넣고 격리 표시를 지워 경고 없이 열리게 한다.
 * 파일 목록과 해시는 웹 주소(HTTPS)의 /api/downloads에서 받아 변조를 막는다.
 */
final class InstallScript {
    private InstallScript() {}

    private static final String TEMPLATE = """
            #!/bin/bash
            # 공과사 Helper 설치 (macOS)
            set -euo pipefail

            API="@@API@@"
            APP="GonggwasaHelper.app"
            # 웹에서 만든 연결 코드(선택): `bash -s -- ABCD-2345`처럼 넘기면 설치 뒤 Helper가 바로 계정에 연결된다.
            CODE="${1:-}"
            if [ -n "$CODE" ] && ! printf '%s' "$CODE" | grep -Eq '^[A-Za-z0-9-]{8,12}$'; then
              echo "연결 코드 형식이 올바르지 않아요. 코드 없이 설치만 진행합니다." >&2
              CODE=""
            fi

            if [ "$(uname)" != "Darwin" ]; then
              echo "이 스크립트는 macOS 전용이에요. Windows는 설치 안내 페이지에서 .exe를 받아 주세요." >&2
              exit 1
            fi
            case "$(uname -m)" in
              arm64) ARCH="arm64" ;;
              x86_64) ARCH="x64" ;;
              *) echo "지원하지 않는 기기예요: $(uname -m)" >&2; exit 1 ;;
            esac

            echo "공과사 Helper 설치 파일을 찾는 중… ($ARCH)"
            ITEM="$(curl -fsSL "$API/api/downloads" | tr '{' '\\n' | grep '"platform":"MACOS"' | grep "\\"arch\\":\\"$ARCH\\"" | head -n 1 || true)"
            URL="$(printf '%s' "$ITEM" | sed -n 's/.*"url":"\\([^"]*\\)".*/\\1/p')"
            SHA="$(printf '%s' "$ITEM" | sed -n 's/.*"sha256":"\\([0-9a-f]*\\)".*/\\1/p')"
            if [ -z "$URL" ] || [ -z "$SHA" ]; then
              echo "맥용 설치 파일을 찾지 못했어요. 설치 안내 페이지에서 직접 받아 주세요." >&2
              exit 1
            fi

            TMP="$(mktemp -d)"
            MNT="$TMP/mnt"
            cleanup() {
              hdiutil detach "$MNT" -quiet >/dev/null 2>&1 || true
              rm -rf "$TMP"
            }
            trap cleanup EXIT

            echo "내려받는 중…"
            curl -fL --progress-bar -o "$TMP/helper.dmg" "$URL"

            echo "파일을 확인하는 중…"
            GOT="$(shasum -a 256 "$TMP/helper.dmg" | awk '{print $1}')"
            if [ "$GOT" != "$SHA" ]; then
              echo "내려받은 파일이 올바르지 않아요(SHA-256 불일치). 설치를 중단합니다." >&2
              exit 1
            fi

            mkdir -p "$MNT"
            hdiutil attach "$TMP/helper.dmg" -nobrowse -readonly -mountpoint "$MNT" -quiet

            DEST="/Applications"
            if [ ! -w "$DEST" ]; then
              DEST="$HOME/Applications"
              mkdir -p "$DEST"
            fi

            # 실행 중인 예전 Helper가 있으면 먼저 끈다.
            pkill -x GonggwasaHelper >/dev/null 2>&1 || true
            sleep 1

            echo "설치하는 중… ($DEST)"
            rm -rf "$DEST/$APP"
            cp -R "$MNT/$APP" "$DEST/$APP"
            # 터미널로 받은 파일에는 보통 없지만, 있으면 지워서 "열지 않음" 경고가 뜨지 않게 한다.
            xattr -dr com.apple.quarantine "$DEST/$APP" >/dev/null 2>&1 || true

            if [ -n "$CODE" ]; then
              echo "설치가 끝났어요. Helper를 실행하고 계정에 연결합니다."
              open "$DEST/$APP" --args "--pair-code=$CODE"
            else
              echo "설치가 끝났어요. Helper를 실행합니다."
              open "$DEST/$APP"
            fi
            """;

    /**
     * Windows용 한 줄 설치(`irm <웹 주소>/install.ps1 | iex`). 설치 파일을 PowerShell로 받아(브라우저 다운로드 표시가 없어 SmartScreen 경고가 뜨지 않는다)
     * SHA-256을 확인하고, 묻지 않는 조용한 설치(/S) 뒤에 바로 실행한다. 관리자 권한은 필요 없다(현재 사용자 폴더에 설치).
     */
    private static final String POWERSHELL = """
            # 공과사 Helper 설치 (Windows)
            $ErrorActionPreference = 'Stop'
            $api = '@@API@@'
            # 웹에서 만든 연결 코드(선택): `$env:GG_CODE='ABCD-2345'; irm ... | iex`처럼 넘기면 설치 뒤 Helper가 바로 계정에 연결된다.
            $code = $env:GG_CODE
            if ($code -and $code -notmatch '^[A-Za-z0-9-]{8,12}$') {
              Write-Host '연결 코드 형식이 올바르지 않아요. 코드 없이 설치만 진행합니다.'
              $code = $null
            }

            Write-Host '공과사 Helper 설치 파일을 찾는 중…'
            $list = Invoke-RestMethod -Uri "$api/api/downloads"
            $item = $list | Where-Object { $_.platform -eq 'WINDOWS' -and $_.arch -eq 'x64' } | Select-Object -First 1
            if (-not $item) { throw '윈도우용 설치 파일을 찾지 못했어요. 설치 안내 페이지에서 직접 받아 주세요.' }

            $setup = Join-Path $env:TEMP 'GonggwasaHelper-setup.exe'
            Write-Host '내려받는 중…'
            $ProgressPreference = 'SilentlyContinue'
            Invoke-WebRequest -Uri $item.url -OutFile $setup -UseBasicParsing

            Write-Host '파일을 확인하는 중…'
            $hash = (Get-FileHash -Path $setup -Algorithm SHA256).Hash.ToLower()
            if ($hash -ne $item.sha256) {
              Remove-Item $setup -Force -ErrorAction SilentlyContinue
              throw '내려받은 파일이 올바르지 않아요(SHA-256 불일치). 설치를 중단합니다.'
            }

            # 실행 중인 예전 Helper가 있으면 먼저 끈다.
            Get-Process -Name 'gonggwasa-helper' -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue

            Write-Host '설치하는 중…'
            Start-Process -FilePath $setup -ArgumentList '/S' -Wait
            Remove-Item $setup -Force -ErrorAction SilentlyContinue

            $exe = Join-Path $env:LOCALAPPDATA 'Programs\\GonggwasaHelper\\gonggwasa-helper.exe'
            if (-not (Test-Path $exe)) {
              $found = Get-ChildItem -Path (Join-Path $env:LOCALAPPDATA 'Programs') -Filter 'gonggwasa-helper.exe' -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1
              if ($found) { $exe = $found.FullName }
            }
            if (Test-Path $exe) {
              if ($code) {
                Write-Host '설치가 끝났어요. Helper를 실행하고 계정에 연결합니다.'
                Start-Process -FilePath $exe -ArgumentList "--pair-code=$code"
              } else {
                Write-Host '설치가 끝났어요. Helper를 실행합니다.'
                Start-Process -FilePath $exe
              }
            } else {
              Write-Host '설치는 끝났어요. 시작 메뉴나 바탕화면의 "공과사 Helper"를 실행해 주세요.'
            }
            """;

    static String renderPowerShell(String apiBase) {
        return POWERSHELL.replace("@@API@@", apiBase);
    }

    static String render(String apiBase) {
        return TEMPLATE.replace("@@API@@", apiBase);
    }
}
