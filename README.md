# 공과사 Backend

GDGoC Growthon 2팀 공과사(Gonggwasa)의 백엔드 레포지토리입니다.

## Tech Stack

| 기술 | 버전 |
| --- | --- |
| Java | 21 |
| Spring Boot | 4.1.3 |
| Spring Security | Spring Boot 의존성 관리 |
| JJWT | 0.12.6 |
| Gradle | 9.9.3 |
| MySQL | 8.4 LTS |

## 개발 환경 구축

Docker Compose를 사용하여 개발 환경을 구성합니다.
컨테이너 내부에서 개발하는 경우 Java, Gradle, MySQL을 별도로 설치할 필요가 없습니다.

### 1. 사전 준비

- Git
- Docker Desktop 또는 Docker Engine + Docker Compose
- IntelliJ IDEA 또는 Visual Studio Code

### 2. 레포지토리 클론

```bash
git clone https://github.com/26-27-GDGoC-Growthon/Team2_Backend.git
cd Team2_Backend
```

### 3. 환경 변수 설정

프로젝트 최상단의 `.env.example` 파일을 복사하여 `.env` 파일을 생성합니다.

**macOS / Linux**

```bash
cp .env.example .env
```

**Windows (PowerShell)**

```powershell
Copy-Item .env.example .env
```

생성한 `.env` 파일에서 다음 환경 변수를 설정합니다.

| 환경 변수 | 설명 | 기본값 |
| --- | --- | --- |
| SPRING_PROFILES_ACTIVE | Spring 실행 프로필 | local |
| DB_NAME | 데이터베이스 이름 | gonggwasa_dev |
| DB_USERNAME | 데이터베이스 사용자 이름 | gonggwasa |
| DB_PASSWORD | 데이터베이스 사용자 비밀번호 | 직접 설정 |
| DB_ROOT_PASSWORD | 데이터베이스 관리자 비밀번호 | 직접 설정 |
| JWT_SECRET | JWT 서명에 사용하는 비밀키 | 직접 설정 |
| ACCESS_EXP | Access Token 유효기간 (ms) | 1800000 (30분) |
| REFRESH_EXP | Refresh Token 유효기간 (ms) | 604800000 (7일) |

`DB_PASSWORD`, `DB_ROOT_PASSWORD`, `JWT_SECRET`은 반드시 직접 설정해야 합니다.

- `JWT_SECRET`은 32바이트 이상의 무작위 문자열을 사용합니다.
- `ACCESS_EXP`와 `REFRESH_EXP`는 밀리초(ms) 단위로 설정합니다.
- Google OAuth 관련 환경 변수는 해당 기능 구현 전까지 비워 두어도 됩니다.

> `.env` 파일에는 민감한 정보가 포함되므로 GitHub에 업로드하지 않습니다.

### 4. Docker 컨테이너 실행

프로젝트 최상단에서 다음 명령어를 실행합니다.

```bash
docker compose up -d --build
```

컨테이너 실행 상태를 확인합니다.

```bash
docker compose ps
```

| 서비스 | 역할 | 포트 | 정상 상태 |
| --- | --- | --- | --- |
| backend | Java 21 개발 환경 | 8080 | Up |
| mysql | MySQL 8.4 데이터베이스 | 3306 | Up (healthy) |

최초 실행 시 이미지 다운로드 및 데이터베이스 초기화에 시간이 소요될 수 있습니다.

> 컨테이너 실행 시 Spring Boot 애플리케이션은 자동으로 실행되지 않습니다.

### 5. 개발 컨테이너 접속

원하는 IDE 또는 터미널을 통해 `backend` 컨테이너에 접속합니다.

#### IntelliJ IDEA

1. Docker 플러그인이 활성화되어 있는지 확인합니다.
2. View → Tool Windows → Services를 선택합니다.
3. Docker → Containers에서 backend 컨테이너를 선택합니다.
4. 컨테이너를 우클릭하여 Open Project → Select Directory를 선택합니다.
5. `/app` 디렉터리를 선택하여 프로젝트를 엽니다.

#### Visual Studio Code

1. Dev Containers 확장 프로그램을 설치합니다.
2. 명령 팔레트를 실행합니다.
3. `Dev Containers: Attach to Running Container...`를 선택합니다.
4. backend 컨테이너를 선택합니다.
5. `/app` 디렉터리를 엽니다.

#### 터미널

```bash
docker compose exec backend bash
```

### 6. Spring Boot 실행

컨테이너 내부의 `/app` 디렉터리에서 실행합니다.

```bash
./gradlew bootRun
```

다음과 같은 로그가 출력되면 정상적으로 실행된 것입니다.

```text
Tomcat started on port 8080
Started GonggwasaApplication
```

- 서버 주소: http://localhost:8080
- 실행 프로필: local
- 종료 방법: Ctrl + C

호스트 터미널에서 직접 실행할 수도 있습니다.

```bash
docker compose exec backend ./gradlew bootRun
```

## 데이터베이스 접속 정보

MySQL Workbench, DBeaver, IntelliJ Database 등을 통해 접속할 수 있습니다.

| 항목 | 설정값 |
| --- | --- |
| Host | 127.0.0.1 |
| Port | 3306 |
| Database | gonggwasa_dev |
| Username | gonggwasa |
| Password | .env의 DB_PASSWORD |

컨테이너 내부에서 MySQL에 접속하는 경우 Host는 `mysql`을 사용합니다.

## 환경 설정

### Spring Profile

| 파일 | 역할 |
| --- | --- |
| application.yml | 공통 설정 |
| application-local.yml | 로컬 개발 환경 설정 |
| application-prod.yml | 운영 환경 설정 |

| 설정 | local | prod |
| --- | --- | --- |
| ddl-auto | update | validate |
| show-sql | true | false |

### JWT

Spring Security와 JWT를 사용하여 사용자 인증을 처리합니다.

- 서버는 Stateless 방식으로 인증 상태를 관리합니다.
- Access Token과 Refresh Token을 구분하여 발급 및 검증합니다.
- 인증이 필요한 API 요청 시 Authorization 헤더에 Access Token을 포함합니다.

| 구분 | 용도 | 기본 유효기간 |
| --- | --- | --- |
| Access Token | API 요청 인증 | 30분 |
| Refresh Token | 토큰 재발급 | 7일 |

인증에 실패한 경우 `401 Unauthorized`,
접근 권한이 없는 경우 `403 Forbidden`을 반환합니다.

### Time Zone

서버와 데이터베이스의 시간대는 UTC를 기준으로 통일합니다.

### Docker Volume

| 볼륨 | 용도 |
| --- | --- |
| mysql-data | MySQL 데이터 영구 저장 |
| gradle-cache | Gradle 캐시 및 의존성 재사용 |

프로젝트 디렉터리는 컨테이너 내부의 `/app`과 연결되어 있어
소스 코드 변경 시 Docker 이미지를 다시 빌드할 필요가 없습니다.

## 주요 명령어

프로젝트 최상단의 호스트 터미널에서 실행합니다.

| 명령어 | 설명 |
| --- | --- |
| `docker compose up -d` | 컨테이너 실행 |
| `docker compose up -d --build` | 이미지 빌드 및 컨테이너 실행 |
| `docker compose ps` | 컨테이너 상태 확인 |
| `docker compose exec backend bash` | 개발 컨테이너 접속 |
| `docker compose exec backend ./gradlew bootRun` | Spring Boot 실행 |
| `docker compose logs -f mysql` | MySQL 로그 확인 |
| `docker compose stop` | 컨테이너 중지 |
| `docker compose down` | 컨테이너 종료 및 제거 |

## 주의사항

- 8080 또는 3306 포트를 다른 프로그램이 사용하고 있다면 포트 충돌이 발생할 수 있습니다.
- `.env` 수정 후에는 `docker compose up -d`를 다시 실행하여 변경 사항을 반영합니다.
- MySQL 최초 초기화 이후 `.env`의 DB 계정 정보를 변경해도 기존 데이터베이스에는 자동으로 반영되지 않습니다.
- `docker compose down` 실행 시 데이터베이스와 Gradle 캐시는 유지됩니다.
- `docker compose down -v` 실행 시 데이터베이스와 Gradle 캐시가 함께 삭제되므로 주의해야 합니다.