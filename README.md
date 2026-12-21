<div align="center">
  
<img width="261" height="98" alt="image 8407" src="https://github.com/user-attachments/assets/ba74c470-47f6-498e-9011-e74c0cdbaf68" />

# Q-FLOW

### 가상 제조 공정 기반 생산·품질 통합 관리 시스템

<img src="https://img.shields.io/badge/Java-21-437291?style=flat-square" alt="Java 21">
<img src="https://img.shields.io/badge/Spring_Boot-4.2.0-6DB33F?style=flat-square&amp;logo=springboot&amp;logoColor=white" alt="Spring Boot 4.2.0">
<img src="https://img.shields.io/badge/Spring_Data_JPA-6DB33F?style=flat-square&amp;logo=spring&amp;logoColor=white" alt="Spring Data JPA">
<img src="https://img.shields.io/badge/MySQL-4479A1?style=flat-square&amp;logo=mysql&amp;logoColor=white" alt="MySQL">
<img src="https://img.shields.io/badge/React-61DAFB?style=flat-square&amp;logo=react&amp;logoColor=20232A" alt="React">
<img src="https://img.shields.io/badge/Vite-646CFF?style=flat-square&amp;logo=vite&amp;logoColor=white" alt="Vite">
<img src="https://img.shields.io/badge/Gradle-02303A?style=flat-square&amp;logo=gradle&amp;logoColor=white" alt="Gradle">

마스크팩 생산 LOT의 진행 상태부터 개별 포장 제품의 검사 결과까지 추적하는 웹 기반 MES
<br />
**개발 기간**
<br />
2026.09.15 - 2026.10.16

</div>

## 📝 소개

**Q-FLOW**는 마스크팩 제조의 원료 칭량부터 최종 포장 검사까지 연결하는 제조 실행 시스템(MES)입니다. 공정마다 발생하는 측정값과 검사 결과를 LOT 번호와 공정 실행번호로 연결해 관리자가 생산 진행 상황과 이상 발생 지점을 추적할 수 있습니다.

공정별 관리자가 알람을 확인하고 조치 결과를 기록하면, 서버는 알람 처리 상태와 품질 검사·승인 결과를 확인해 후속 공정의 진행 여부를 결정합니다. 서버 내 데이터 생성기가 원료 칭량값, 센서값, 검사 결과를 저장하므로 실제 장비 없이도 전체 공정과 예외 상황을 시연할 수 있습니다.

**제조 공정**

```text
대기 LOT 등록 → 원료 칭량 → 가열·혼합 → 냉각 → 벌크 검사 → 최종 포장 검사
```

| 주요 기능 | 설명 |
| --- | --- |
| LOT·공정 관리 | LOT 등록, 공정 시작·종료·재개, 실행 이력 조회 |
| 공정 데이터 생성 | 공정 실행과 연동하여 원료 실측량, 센서값, 벌크 검사 및 포장 제품 데이터를 생성·저장 |
| 공정 모니터링 | LOT별 진행 상태, 온도·교반속도 등의 측정값과 불량률을 조회 |
| 품질 검사·승인 | LOT 단위로 벌크를 검사하고 개별 포장 제품의 합격·폐기 여부를 기록 |
| 이상 감지·조치 | 활성 규칙에 따라 이상을 판정하고, 알람 확인·조치 이력과 규칙 개정 이력을 관리 |
| 관리자 권한 | 최고관리자와 1~5공정 관리자의 시스템 설정 및 업무 처리 권한을 구분 |

### 화면 구성

| 공정 모니터링 | 이상 감지 팝업 | 실시간 센서 모니터링 |
| :---: | :---: | :---: |
| <img width="680" height="347" alt="스크린샷 2026-10-15 173246 1" src="https://github.com/user-attachments/assets/49f94783-b0e5-4141-b33b-ff4b9b76eb87" /><br /><br /><strong>품질·불량 관리</strong><br /><br /><img width="670" height="339" alt="스크린샷 2026-10-15 173102 1" src="https://github.com/user-attachments/assets/0e1329fb-8ba5-4d41-b24f-2c9bf80c737c" /> | <img width="340" height="743" alt="스크린샷 2026-11-26 131405 1" src="https://github.com/user-attachments/assets/0db080b1-ac8f-4003-89bb-3062c15f2b46" /> | <img width="543" height="683" alt="스크린샷 2026-11-26 131436 1" src="https://github.com/user-attachments/assets/eeeec7dd-9d9c-4862-8ed4-4f6893eacdb3" /> |


<br />

## 🗂️ APIs
관리자 웹에서 사용하는 대표 REST API입니다. 보호된 API는 로그인 세션과 작업별 관리자 권한을 확인합니다.

[API Controller 코드](src/main/java/springproject/controller/) · [API 접근 권한](ACCESS_CONTROL.md#서버)

<br />

## ⚙ 기술 스택

### Back-end

| 구분 | 기술 |
| --- | --- |
| 언어·프레임워크 | Java 17, Spring Boot 4.1.1, Spring MVC |
| 데이터 접근 | Spring Data JPA, Hibernate |
| 인증·인가 | `HttpSession`, Spring MVC Interceptor, Spring Security Crypto |
| 스케줄링·통신 | Spring Scheduler, `RestClient` |
| 보조 라이브러리 | Lombok, OpenCSV |

### Front-end

| 구분 | 기술 |
| --- | --- |
| 화면·빌드 | JavaScript, React, Vite |
| 라우팅·API 연동 | React Router, Axios |
| 차트·알림 | Chart.js, react-chartjs-2, 주기 조회(Polling) |

### Infra

- **MySQL**에 생산 LOT, 공정 실행, 측정값과 품질 검사 이력을 저장합니다.

### Tools

- **Gradle**로 백엔드를 빌드하고, **Git·GitHub**로 코드를 관리합니다.

<br />

## 🛠️ 프로젝트 아키텍처

<img width="1742" height="830" alt="Group 28" src="https://github.com/user-attachments/assets/13ebabc5-69b3-4bdb-ae0f-aa25df9960ce" />

사용자(관리자) 웹은 Spring REST API로 LOT·공정·품질 정보를 조회하고 변경합니다. 서버는 Controller에서 요청을 받고 Service에서 공정 전환과 품질 검사에 필요한 업무 규칙을 적용하며, Repository를 통해 MySQL에 데이터를 저장합니다.

서버 내 스케줄러는 진행 중인 공정에 맞는 샘플을 생성하고 기존 REST API로 저장합니다. 데이터는 **LOT 번호 → 공정 실행번호 → 측정·검사 기록**으로 연결되며, 최종 포장 제품은 `pouch_id`로 식별합니다.

<br />

## 🤔 기술적 이슈와 해결 과정

- **공정 종료 후 후속 공정의 진행 여부 판단**
  - 공정 종료와 전환을 구분했습니다. 진행을 막는 알람이나 승인 대기가 있으면 후속 공정을 보류하고, 조건이 충족되면 종료·재개 응답을 통해 다음 실행을 연결합니다. [공정 전환 로직](src/main/java/springproject/service/Process_execution_Service.java)
- **실제 장비 없이 공정 데이터와 예외 흐름 검증**
  - 스케줄러와 데이터 생성기를 연결해 공정별 측정·검사 요청을 기존 저장 API로 보냅니다. 저장에 실패한 요청을 보관하고, 재시도 시 같은 샘플을 사용하도록 구성했습니다. [생성기 실행 흐름](SIMULATION.md)
- **규칙 개정 후에도 이전 이상 판정의 근거 보존**
  - 기존 규칙을 비활성화하고 수정본을 새로 저장합니다. 이미 생성된 이상 이력은 판정 당시 참조한 규칙을 유지합니다. [규칙 개정 로직](src/main/java/springproject/service/Anomaly_rule_Service.java)
- **동시 요청으로 인한 조치 이력 충돌 방지**
  - 트랜잭션에서 조치 대상을 잠그고 상태를 확인합니다. 완료된 조치와 동일한 요청은 기존 결과를 반환하고, 내용이 충돌하면 `409 Conflict`로 응답합니다. [알람 조치 로직](src/main/java/springproject/service/Anomaly_event_Service.java)
- **관리자별 변경 권한 적용**
  - 서버에서 로그인 세션과 DB의 최신 역할·활성 상태를 확인합니다. 역할에 따라 시스템 설정과 원료·센서·검사 데이터 변경 범위를 제한합니다. [관리자 접근 정책](ACCESS_CONTROL.md)
