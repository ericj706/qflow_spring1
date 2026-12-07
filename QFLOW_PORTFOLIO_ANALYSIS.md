# Q-FLOW 백엔드 포트폴리오 코드 분석

마스크팩 제조공정 모니터링 프로젝트에서 공정 데이터 조회, 생산·품질 집계, 사원번호 기반 인증을 어떻게 구현했는지 정리했다. 개인 포트폴리오의 대표 사례는 **LOT 기준 공정 모니터링 API의 구현 이력**과 **이름에서 사원번호로 변경한 로그인 식별 기준**이다. 현재 공정 전이와 LOT 마감은 팀 설계 설명에 활용할 수 있다.

## 1. 분석 기준과 개인 기여

현재 워킹트리와 로컬 HEAD 6927ae7을 기준으로 정적 분석했다. Git 설정과 체크아웃 브랜치가 모두 hsyonii이므로 해당 커밋 계정을 본인으로 가정했다. Git 작성자는 변경 기록의 근거이며 실제 업무 분담이나 공동 작업은 본인 확인이 필요하다. 커밋에 포함된 파일은 diff를, 현재 코드의 대표 구간은 blame을 확인했다. DB 기동, API 실행, 쿼리 실행계획 및 성능 측정은 수행하지 않았다.

| 구분 | 확인된 변경과 포트폴리오 표현 |
|---|---|
| 개인 추정 · 공정 모니터링 구현 이력 | hsyonii의 981ad4a에서 Process_execution_Controller 및 Service에 GET /mask/process-executions/dashboard와 getDashboardData를 추가했다. Process_execution_Dto의 대시보드 응답 구조와 LOT·실행 ID 조회를 위한 Batches, Process_execution, Material_dispensing, Bulk_qc, Filling_packaging, Sensor_telemetry Repository 변경이 함께 들어갔다. seungy07의 25e855d에서 해당 대시보드 경로와 구현이 제거됐다. |
| 개인 추정 · 차트 조회 연동 | e58bccb에서 Filling_packaging_Controller.getChartSummary의 선택 파라미터 기본값을 빈 문자열로 맞추고, 당시 Filling_packaging_Repository.find15minSummary를 수정했다. 당시 diff는 15분 결과에서 defectRate 선택 컬럼을 제거했고 현재 쿼리는 다시 defectRate를 반환한다. 72716ce는 imports 정리다. |
| 개인 추정 · 로그인과 세션 | e6339b8에서 Users_Controller와 Users_Service에 로그인·로그아웃·세션 조회가 추가됐다. aadd8b0에서 이름 조회를 사원번호 PK 조회로 전환하고 /me의 로그인 판단을 세션의 사용자 ID 기준으로 바꿨다. beece49는 사용자 API의 credential 허용 CORS 추가다. 후속 4d8cc21에는 ericj706의 입력 처리 수정이 있다. 현재 Users_Repository에는 이름 조회 선언이 다시 있으나 로그인은 findById를 사용한다. |
| 개인 추정 · 데이터 모델과 조회 | f4ec2f6에서 Users_Entity, 초기 배치·칭량 Entity 및 BaseTime 변경이 확인된다. e64d3a5, 752916d, c940cd7에 배치·칭량 DTO, 배치 Entity 및 배치·칭량 조회 계층 변경 기록이 있다. 현재 각 기능 전체의 단독 소유를 이 이력으로 판단할 수 없다. 6927ae7의 알람 목록 변경은 들여쓰기 정리다. |
| 팀 · 현재 KPI 및 도메인 작업 | ericj706의 1fe986b가 대시보드 KPI Controller·Service·Repository·Projection을 추가했다. seungy07의 7df3ccc에서 역할별 관리자 배정, 76992aa에서 벌크 검사 자동 처리 관련 변경이 확인된다. Users_Dto의 비밀번호 제외 구간 blame은 seungy07의 9137eaa다. 공정 전이·계측 판정·LOT 마감을 팀 설계로 설명한다. |
| 팀 · 다른 브랜치 | ericj706의 e6d8fac는 로컬 origin/main 참조에 포함되어 있으며 ApiAccessPolicy 등을 추가한다. 현재 HEAD의 조상에 해당하지 않고 워킹트리에서 해당 정책 클래스를 확인할 수 없다. 발표 기준 브랜치가 origin/main이라면 권한과 공정 정책을 해당 버전으로 다시 대조해야 한다. |
| 작성자 미확인 | 커밋되지 않은 Users_Service 변경에서 단건 조회 실패가 404로 바뀌어 있다. Simulation_Service, 빌드·설정 변경 및 미추적 테스트에도 현재 작업 사본만으로 작성자를 부여할 수 없다. |

이하 Java 경로는 모두 **src/main/java/springproject/** 기준이다.

## 2. 핵심 비즈니스 로직

### 2.1 LOT 기준 공정 흐름과 센서 조회 · 981ad4a 구현 이력

- **요구사항·이유** · 동일 LOT의 단계별 상황과 센서 측정값을 한 응답으로 구성한다. LOT는 생산 단위를, executionId는 그 LOT 안에서 실제로 실행된 구간을 식별한다.
- **입력·처리** · 시작시간 역순 LOT 목록에서 요청 batchId를 trim해 사용하고, 선택값이 비어 있으면 첫 LOT를 선택한다. LOT 목록이 비면 null을 반환한다. 선택 LOT의 칭량·실행·벌크 QC·포장 기록을 읽고 실행 ID 목록으로 센서 기록을 시간 오름차순 일괄 조회한다.
- **판단 기준** · 가열/혼합 및 냉각 실행을 공정명으로 찾으며 당시 영문 코드 HEAT_MIX, COOLING도 받았다. 단계 상태는 기록 존재와 후속 기록 존재로 유도했다. 예를 들어 칭량 데이터와 가열 실행이 있으면 칭량을 완료로 표시했고, 포장 기록이 있으면 포장을 완료로 표시했다.
- **결과** · activeBatchId, batchList, stages, latestTelemetry, telemetryHistory를 응답으로 조립했다. 센서가 있으면 정렬된 목록의 마지막 레코드를 최신값으로 채웠다.
- **기술적 의의** · 생산 ID와 실행 ID를 분리하고, 실행별 센서 조회 루프 없이 IN 조건으로 이력을 가져오는 조회 모델이다. 응답의 상태는 기록에서 추론한 표시값으로 실제 실행 status와 어긋날 수 있다. 센서 이력에는 구간 제한이 없다.
- **근거** · controller/Process_execution_Controller.java, service/Process_execution_Service.java의 getDashboardData, model/dto/Process_execution_Dto.java의 DashboardResponse·ProcessStageStatus·RealtimeTelemetry, model/repository/Sensor_telemetry_Repository.java의 findByExecutionIdInOrderByTimestampAsc. 모두 981ad4a에서 확인한다.

### 2.2 제조공정 실행과 다음 공정 연결 · 현재 팀 구현

- **요구사항·이유** · 정해진 순서로 실행을 만들고, 작업 종료 시각과 다음 단계 진행 가능 여부를 각각 기록해야 한다.
- **입력·처리** · save는 batchId와 processCode를 받는다. 대기 상태이고 실행 이력이 없는 LOT에서 원료 칭량만 직접 시작하며 LOT와 실행을 진행중으로 바꾼다. finish와 resume은 executionId로 LOT를 찾고 LOT 행부터 잠근 뒤 실행 행을 잠근다.
- **판단 기준** · 원료 칭량 → 가열/혼합 → 냉각 → 벌크 검사 → 최종 포장 검사. finish는 진행중 실행에서만 가능하며 시작 시각을 검증하고 소요 분을 소수점 둘째 자리로 반올림한다. 칭량·센서·벌크·포장별 판정 메서드를 호출한다. 조치 및 검사 조건이 충족되고 다음 공정이 있으면 자동으로 실행한다.
- **결과** · 대기 사유가 있어도 현재 실행을 완료로 기록할 수 있으며 응답에 nextProcessStatus와 message를 담는다. 후속 실행은 같은 LOT와 previousExecution을 참조한다. finish에서 즉시 시작하면 이전 종료시각을, resume으로 시작하면 재개 시각을 사용한다. resume에서 후속 실행이 이미 존재하면 해당 실행을 반환한다.
- **기술적 의의** · 실행 완료와 진행 가능 여부를 분리하고 실행 연결을 저장해 이력 추적 및 재시도 처리를 지원한다. 중복 조회 검사, 비관적 잠금 및 previous_execution_id 유일 매핑이 서로 다른 층에서 중복 생성 억제에 관여한다.
- **근거** · service/Process_execution_Service.java의 save, finish, getNextProcessCode, resume, model/entity/Process_execution_Entity.java의 previousExecution, model/repository/Process_execution_Repository.java의 findNextByExecutionId.

### 2.3 이상 대응과 벌크 검사 통과 조건 · 현재 팀 구현

- **요구사항·이유** · 조치가 필요한 이상이나 확정되지 않은 품질 판정이 후속 생산에 전달되는 것을 제어한다.
- **입력·처리** · Measurement_check_Service의 실행별 메서드가 실행 ID로 데이터를 읽고 측정값과 규칙을 비교한다. checkSeverity는 심각 범위를 먼저, 주의 범위를 다음에 검사한다. 실행 검사 메서드의 MANDATORY 전파는 호출 측 쓰기 트랜잭션에 참여하도록 요구한다. 알람 판정 이후 동일 실행의 알람 상태를 읽는다.
- **알람 판단** · 정상은 통과. 주의는 1~3공정에서 미확인이어도 통과하고, 벌크·포장은 확인됨 또는 조치완료가 필요하다. 심각은 조치완료 및 공백이 아닌 조치 내용이 필요하다. 심각도의 확인→조치 순서는 Anomaly_event_Service에서 검증한다. 알려지지 않은 심각도는 진행 보류다.
- **QC 판단** · 정상 자동 판정 경로는 수동 승인 정보가 없고 기록이 있으며 이미 확정된 비합격 결과가 없을 때 종합 결과와 자동합격 플래그를 기록한다. 진행 판단 때 자동합격 기록의 LOT 및 종합판정을 확인한다. 수동 승인은 사용자·검사 존재, 실행과 LOT 일치, 합격 또는 불합격 확정을 검사한다. 다음 단계 진행에는 승인 메타데이터와 종합 합격, 외관·미세기포의 합격 또는 적합이 필요하다. 이미 동일 검사 승인이 완료되면 기존 정보를 반환하고 후속 실행 생성 뒤에는 승인 대상 변경을 막는다.
- **재개 분기** · 완료된 벌크 실행에서 pH·점도 자동판정 주의/심각 알람이 실제로 있었고 조치 조건이 끝났으며 모든 검사 기록의 LOT와 외관·미세기포 조건이 맞고 기존 비합격 확정값이 없으면 종합 합격으로 확정한다. 기존 수동 승인 정보가 있는 실행을 제외하며 자동합격 플래그의 기존 의미를 유지한다.
- **결과·의의** · 진행 보류 사유를 전달하고 승인 대상과 실제 생산 실행을 대조한다. 측정 판정, 조치 이력, 다음 단계 허용 조건이 각각 독립적으로 설명 가능하다.
- **근거** · service/Process_execution_Service.java의 checkAlarmStatus, approveBulkQc, checkBulkQcStatus, completeHandledBulkQc. service/Measurement_check_Service.java의 checkSeverity, checkBulkQcExecution. service/Anomaly_event_Service.java의 confirm, completeAction.

### 2.4 포장 판정과 생산 LOT 마감 · 현재 팀 구현

- **요구사항·이유** · 특정 최종 포장 실행의 제품 판정이 끝난 뒤 확정된 수량을 LOT에 기록한다.
- **입력·처리** · 제품 등록은 pouchId·executionId·userId로 검증하며 executionId에서 LOT를 찾는다. 공정 종류와 진행중인 LOT·실행을 확인하고 ID 중복 및 사용자 존재를 검사한다. 등록에서 판정 생략이 가능하며 판정 수정에는 합격·불합격 값이 필요하다. 수정은 LOT→실행→제품 순서로 잠금을 획득한다.
- **판단 기준** · 마감은 executionId 기준 총건수·합격·불합격을 집계한다. 제품 0개, 미판정 수량인 총건수−합격−불합격이 양수, Integer 저장 범위 초과를 409로 처리한다. 알람 처리가 대기 중이면 LOT 마감을 보류한다.
- **결과** · actualUnits에는 양품 수량, defectUnits에는 불합격 수량을 저장한다. LOT의 종료시간에는 최종 포장 공정의 실제 종료시각을 사용한다. 완료 LOT의 시간·수량을 반복해서 갱신하지 않는다.
- **기술적 의의** · 제품 상세 변경과 마감에 동일한 LOT·실행 잠금 순서를 사용하고, 통계의 기준을 LOT 전체에서 마감 대상 실행으로 좁혔다. JPA 변경 감지로 같은 트랜잭션 안에서 LOT 변경을 반영한다.
- **근거** · service/Filling_packaging_Service.java의 save, updateResult, service/Process_execution_Service.java의 checkPackagingResult, completeBatch, model/repository/Filling_packaging_Repository.java의 findSummaryByExecutionId.

### 2.5 대시보드 KPI·차트·목록 집계 · 현재 팀 구현과 개인 변경 이력

- **요구사항·이유** · 대시보드에는 선택 LOT와 전체 생산의 수량을 제공하고, 추세 화면에는 시간 또는 LOT 단위 집계가 필요하다.
- **입력·처리** · dashboard-stats는 필수 batchId를 trim해 Repository의 native SQL을 호출한다. 조건부 COUNT로 선택 LOT 합격·불합격·전체와 전역 불합격·전체를 구하고, 상관관계가 없는 별도 스칼라 서브쿼리로 입력 LOT의 알람 수를 같은 SQL 결과에 담는다. 최신 LOT 자동 선택이나 LOT 존재 검증은 이 메서드에서 수행하지 않는다.
- **차트 분기** · daily 기본, hourly, lot, 15min/15분별, recent5/recentLot. 15분은 batchId가 없으면 빈 목록이다. 날짜가 둘 다 비면 최근 6개월부터 오늘까지이며 종료일 다음 날 00:00 미만을 사용한다. SQL의 LOT 필터는 15분 경로에 적용된다. 최근 5 LOT는 시작시간 기준으로 선택하고 LEFT JOIN하며 포장 기록이 없는 LOT도 포함한다. 해당 경로는 별도의 날짜 파라미터를 사용하지 않는다.
- **판단 및 결과** · KPI의 불합격은 정확히 '불합격'인 행이다. 차트의 failCount는 '합격' 이외 또는 NULL을 포함하고 defectRate는 그 수를 그룹 총건수로 나눈 백분율을 두 자리로 반올림한다. 따라서 미판정이 있다면 같은 데이터의 KPI 불합격과 차트 불량률이 다를 수 있다. KPI는 건수 Projection이고 비율 필드를 반환하지 않는다.
- **목록** · 검색은 20건 페이지, 날짜·LOT·라인·검사상태·최종판정·담당자 조건을 사용한다. Page_response에 붙이는 getSummary는 날짜 범위만 사용해 판정별 건수를 계산하므로 나머지 필터를 적용한 목록과 요약 카드의 모집단이 다를 수 있다.
- **기술적 의의** · DB에서 그룹화하고 Projection으로 집계 결과만 전달한다. KPI SQL은 전체 포장 행을 집계 범위로 삼으므로 호출 통합만으로 응답시간 개선을 주장할 근거는 없다. 실제 화면 요청 횟수와 숫자 매핑은 실행 검증이 필요하다.
- **근거** · controller/Filling_packaging_Controller.java의 getDashboardStats, getChartSummary, findAll, service/Filling_packaging_Service.java의 동명 조회 및 getSummary, model/repository/Filling_packaging_Repository.java의 findDashboardStats, find15minSummary 외 집계 메서드, model/dto/chart/Dashboard_Stats_Dto.java, Chart_Dto.java.

### 2.6 사원번호·세션과 공정 담당자 배정

- **요구사항·이유** · 로그인 시 사용자 식별과 활성 상태를 확인하고, 로그인 후 역할 문맥을 조회할 수 있게 한다. 담당자 배정에서는 해당 공정에 배정 가능한 활성 관리자를 찾아야 한다.
- **인증 입력·분기·결과** · 로그인 JSON의 userId를 숫자로 변환한다. Service는 양수 ID와 비어 있지 않은 비밀번호를 확인하고 findById로 사용자를 조회한다. 비활성 및 비밀번호 불일치는 실패이며 Controller는 관련 예외를 400으로 응답한다. 성공하면 HttpSession에 ID·이름·역할을 저장하고 Users_Dto를 반환한다. 현재 /me는 ID가 없으면 401, 있으면 이름·역할을 반환한다. 로그아웃은 세션을 무효화한다.
- **담당자 배정 입력·분기·결과** · 공정명을 1~5공정관리자 역할로 매핑하고 활성 관리자를 사용자번호 오름차순으로 잠금 조회한다. 진행중 실행 또는 진행중 LOT에서 후속 실행 없이 완료된 실행까지 배정 중으로 센다. 활성 후보가 없거나 모두 배정 중이면 409다.
- **기술적 의의와 범위** · PK를 식별자로 사용해 이름에 의존하는 조회를 줄였고, 팀의 배정 로직은 역할과 업무 점유 상태를 함께 고려한다. 현재 브랜치에서 확인되는 역할 세션은 사용자 문맥이며 전역 API 접근 제어 연결은 확인되지 않는다. 비밀번호 필드명은 passwordHash이고 구현은 입력값과 equals 비교를 한다. 별도 해시 검증기의 사용 근거는 없다.
- **근거** · controller/Users_Controller.java의 login, getCurrentUser, logout, service/Users_Service.java의 login, model/dto/Users_Dto.java의 from, model/repository/Users_Repository.java의 findManagersForUpdate, service/Process_execution_Service.java의 findProcessManager, model/repository/Process_execution_Repository.java의 countAssignedProcesses.

## 3. 데이터베이스와 API 설계

| 모델 | 키와 관계 | 사용 이유 |
|---|---|---|
| batches / Batches_Entity | batch_id PK, user_id 참조 | 생산 단위의 계획·수량·상태와 시간 |
| process_execution / Process_execution_Entity | execution_id PK, batch_id 및 manager_user_id 참조. previous_execution_id는 자기 참조 OneToOne과 unique 매핑 | 한 LOT의 여러 실행을 시간과 순서로 추적 |
| material_dispensing / Material_dispensing_Entity | 칭량 ID, batch_id·execution_id·user_id | LOT와 실행의 칭량 실적 |
| sensor_telemetry / Sensor_telemetry_Entity | 센서 기록 ID, execution_id·user_id. source_sample_id unique 매핑 | 센서 시계열의 실행 단위 연결 |
| bulk_qc / Bulk_qc_Entity | qc_id 및 batch_id·execution_id·user_id. 실행 Entity가 final_qc_id·qc_approved_by를 별도 참조 | 여러 검사 기록 중 승인 대상과 승인자 추적 |
| filling_packaging / Filling_packaging_Entity | pouch_id PK, batch_id·execution_id·user_id | 제품 단위 추적, LOT 기준 KPI 및 실행별 마감 |
| anomaly_event 및 anomaly_rule | 알람이 실행·LOT·사용자 등에 연결되고 규칙 데이터로 측정값 판정 | 측정과 조치 이력을 단계 진행 판단에 사용 |
| users / Users_Entity | user_id PK, role·isActive | 사용자 식별, 세션 문맥, 공정 관리자 선택 |

외래키와 유일성은 JPA 매핑 근거다. 발표 시 실제 운영 DB의 제약·인덱스 적용은 별도 확인이 필요하다. 워킹트리의 개발 설정은 MySQL과 ddl-auto=create-drop을 사용한다.

| 현재 API · 공통 접두사 /mask | 입력 → 결과 |
|---|---|
| GET /process-executions 및 /{execution_id} | 날짜·LOT·공정·상태 및 페이지 또는 실행 ID → Execution DTO 목록·상세 |
| POST /process-executions | Process_execution_Start_Dto → 첫 실행 생성 |
| PATCH /process-executions/{execution_id}/finish 또는 /resume | 실행 ID → Process_execution_Finish_Dto의 완료 실행, 다음 실행, 상태·메시지 |
| PATCH /process-executions/{execution_id}/qc-approval | Process_execution_QcApproval_Dto → 승인 메타데이터가 반영된 실행 |
| GET /filling-packagings/summary 및 /dashboard-stats | 그룹·기간·LOT 또는 필수 LOT → Chart_Dto 목록 또는 Dashboard_Stats_Dto |
| POST /filling-packagings 및 PATCH /filling-packagings/{pouch_id}/result | 저장 DTO 또는 판정 수정 DTO → 포장 상세 DTO |
| POST /users/login, POST /users/logout, GET /users/me | JSON·세션 → 사용자 DTO, 세션 무효화, 로그인 사용자 문맥 |
| GET /bulk-qc/executions/{executionId}, GET /anomaly-events/executions/{executionId} | 실행 ID → 관련 검사·이상 데이터 |

- **계층** · Controller가 경로·검색 파라미터·요청 본문을 바인딩한다. Service는 조건 검사, 집계 범위 결정, 상태 변경, 엔티티→DTO 매핑을 맡는다. Repository는 PK 조회, JPQL 조건검색·집계, MySQL native SQL, 잠금 조회를 제공한다. 실행 검색은 기간의 반개구간, 20건 페이지, 시작시각과 실행 ID의 역순을 사용한다.
- **요청·응답 모델** · 검색/시작/승인/제품 등록·수정 DTO가 입력의 목적을 드러낸다. Page_response가 페이지 데이터와 부가 집계를 전달한다. Finish DTO가 완료와 진행 상태를 함께 반환한다. 로그인은 Map 입력, 사용자 응답은 Users_Dto를 사용한다. from 매핑에서 passwordHash를 채우지 않으며 필드는 JSON 및 toString 제외 처리된다.
- **트랜잭션** · 공정 생성·종료·재개·승인과 포장 쓰기는 READ_COMMITTED를 지정한다. 핵심 경로는 PESSIMISTIC_WRITE로 LOT부터 보호한다. 공정 종료 중 예외가 발생하면 해당 트랜잭션의 변경이 기본 롤백 규칙을 따른다. 읽기 전용 지정은 일부 단건·인증·이상 조회에 보인다.
- **예외** · 대표 쓰기 경로에서 400은 잘못된 입력, 404는 연결 대상 부재, 409는 공정 순서·상태·중복·정합성 충돌을 나타낸다. Controller별로 문자열 응답, ResponseStatusException, null 반환 방식이 섞여 있어 공통 오류 계약은 개선 여지가 있다.

## 4. 기술적 선택, 검증 가능한 변경 이력과 후속 후보

| 성격 | AS-IS → TO-BE 또는 관찰 근거 | 발표 시 설명 |
|---|---|---|
| 개인 추정 · 실제 변경 | username 전달 → 사원번호 userId 파싱 및 PK 조회. aadd8b0 | 식별자 전환 이유로 동명이인 가능성과 식별자의 안정성을 설명할 수 있다. 실제 동명이인 장애 발생 여부는 추가 확인이 필요하다. 결과는 ID 기반 사용자 식별과 ID 기준 세션 확인이다. |
| 개인 추정 · 실제 변경 | LOT/날짜 query param 생략 시 null → 기본 빈 문자열 계약. e58bccb | 당시 Controller와 차트 입력 계약을 맞춘 변경이다. 당시 defectRate 제거의 의도 및 사용자 영향은 커밋만으로 확인하기 어렵다. |
| 개인 추정 · 구현과 제거 이력 | 981ad4a의 LOT 통합 응답 추가 → 25e855d에서 제거 | 커밋 제목은 오류 관련 제거를 시사한다. 정확한 컴파일·기동·데이터 오류 여부와 원인은 확인되지 않는다. 과거 코드에서 센서 accessor 표기가 섞여 있으므로 해당 리비전 빌드 결과가 필요하다. |
| 팀 · 집계 통합 | 1fe986b의 Controller·Service·Projection·조건부 COUNT | 현행 API 하나에서 두 범위의 건수를 제공한다. 네트워크 호출 절감 실적, 응답속도 개선율, 기존 6개 호출의 실제 적용 여부는 실행 로그나 화면 소스가 필요하다. |
| 팀 · 재시도와 데이터 정합성 | LOT 행 잠금 + 후속 실행 조회 + 이전 실행 유일 매핑 | 同 LOT의 연속·동시 종료와 재개, 포장 마감과 판정 수정 경합이 검증 후보다. 기존 다음 실행은 재사용하지만 finish 재호출은 진행 상태 검사에서 409가 가능하다. 모든 쓰기 경로가 같은 잠금 순서를 따르는지는 별도 테스트가 필요하다. |
| 개선 후보 · 대시보드 정의 | 차트는 미판정 포함, KPI 및 마감은 명시적 불합격만 반영. 목록 요약은 날짜만 필터링 | 양품·불합격·미판정을 별도 정의하고 모집단을 응답에 명시한다. 같은 검색조건을 요약과 목록에서 공유하는 방향을 면접에서 제안할 수 있다. |
| 개선 후보 · 데이터 볼륨 | 과거 통합 API에서 전체 이력 반환. 현재 KPI에서 전역 COUNT, 후보 관리자별 배정 COUNT | 실행별 최근 센서와 기간·페이지 조회 분리, KPI 실행계획 확인, 관리자 가용성 조회 단일화가 후보이다. 측정 후 대안을 선택할 수 있다. |
| 개선 후보 · 인증과 운영 | 현재 세션 역할 제공, 문자열 비교, 일부 요청의 userId 존재 검사 | 공통 요청 인가, 세션 사용자와 행위자 일치, 단방향 비밀번호 검증, 오류 응답 표준화의 적용 범위를 정할 수 있다. 비교할 팀 이력은 e6d8fac이며 현재 브랜치와 배포 기준을 먼저 확인해야 한다. |

## 5. 추천 핵심 코드 5개

발췌문은 표시한 버전의 핵심 구간이다. 생략한 유효성 검사와 응답 구성은 위 처리 흐름을 함께 읽으면 된다.

### 1순위 · LOT의 실행 ID를 모아 센서 이력 연결

**선정 이유** · 개인의 공정 분석과 다중 테이블 조회 설계가 한 구간에 드러난다. **키워드** · LOT, execution ID, IN 조회, 응답 조립. **면접** · 한 LOT 안에 여러 공정 실행이 있으므로 센서 시계열과 공정의 대응은 실행 ID를 통해 추적한다. 최신값과 전체 이력을 같은 목록에서 만들었던 구조의 메모리·응답 크기 한계까지 설명할 수 있다.

경로 및 메서드 · 981ad4a의 service/Process_execution_Service.java, getDashboardData.

~~~java
List<Long> execIds = executionList.stream()
        .map(Process_execution_Entity::getExecution_id)
        .collect(Collectors.toList());

List<Sensor_telemetry_Entity> telemetryList = execIds.isEmpty()
        ? Collections.emptyList()
        : telemetryRepository.findByExecutionIdInOrderByTimestampAsc(execIds);
~~~

### 2순위 · 이름 조회를 사원번호 PK와 세션으로 연결

**선정 이유** · 식별자 변경이 API, 서비스 조회, 세션 계약에 걸쳐 있다. **키워드** · PK 조회, 활성 계정, HttpSession, 민감정보 제외 DTO. **면접** · 사원번호의 업무적 의미와 /me에서 세션 ID로 인증 상태를 확인하는 흐름을 설명한다. 권한 인가와 배정 정책은 각각 별도의 관심사다.

경로 및 메서드 · 현재 service/Users_Service.java, login. 변경 근거 e6339b8, aadd8b0.

~~~java
Users_Entity user = ur.findById(userId)
        .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 사원 번호입니다."));
if (user.getIsActive() == null || !user.getIsActive()) {
    throw new IllegalStateException("활성화되지 않은 계정입니다. 관리자에게 문의하세요.");
}
~~~

~~~java
session.setAttribute("LOGIN_USER_ID", user.getUserId());
session.setAttribute("LOGIN_USER_NAME", user.getUserName());
session.setAttribute("LOGIN_USER_ROLE", user.getRole());
return Users_Dto.from(user);
~~~

### 3순위 · LOT 내 15분 버킷 집계

**선정 이유** · 개인 변경 이력과 현재 조회 설계를 함께 설명할 수 있다. **키워드** · 시간 버킷, 조건부 집계, 반개구간, native SQL. **면접** · 10:29의 분을 15로 나눈 나머지 14를 빼 10:15 그룹으로 정렬한다. 요청 LOT로 데이터를 좁히고 날짜 상한을 다음 날 자정 미만으로 적용한다. 현재 defectRate와 날짜 경계 구현에는 후속 변경이 반영됐다.

경로 및 메서드 · model/repository/Filling_packaging_Repository.java, find15minSummary. 비교 커밋 e58bccb.

~~~sql
DATE_FORMAT(
    DATE_SUB(timestamp, INTERVAL MINUTE(timestamp) % 15 MINUTE), '%Y-%m-%d %H:%i'
) AS timeGroup,
COUNT(CASE WHEN final_disposition IN ('합격') THEN 1 END) AS passCount,
COUNT(CASE WHEN final_disposition NOT IN ('합격') OR final_disposition IS NULL THEN 1 END) AS failCount,
~~~

### 4순위 · 후속 실행 조건과 재개 결과 · 팀 코드

**선정 이유** · 이벤트 조치, QC, 공정 상태, 중복 요청을 한 도메인 흐름에서 설명할 수 있다. **키워드** · 상태 전이, 비관적 잠금, 자기 참조, 재시도. **면접** · finish는 진행중 실행의 종료를 처리하고 resume은 완료 실행의 대기 조건을 재검사하며 기존 후속 실행을 반환하는 이유를 설명한다.

경로 및 메서드 · service/Process_execution_Service.java, finish 및 resume.

~~~java
boolean alarmsHandled = checkAlarmStatus(entity);
String qcBlockReason = checkBulkQcStatus(entity);
~~~

~~~java
boolean startNext = nextProcessCode != null && alarmsHandled && qcBlockReason == null;
~~~

### 5순위 · 실행별 포장 판정 완료와 LOT 마감 · 팀 코드

**선정 이유** · 집계가 보고서와 별도로 쓰기 허용 조건에 사용되는 사례다. **키워드** · Execution Projection, 미판정, 정합성, 변경 감지. **면접** · 미판정 제품이 하나라도 남으면 수량 마감을 막고, 합격 수량과 불합격 수량을 분리해 저장하는 이유를 설명한다.

경로 및 메서드 · service/Process_execution_Service.java, checkPackagingResult 및 completeBatch. model/repository/Filling_packaging_Repository.java, findSummaryByExecutionId.

~~~java
long pendingCount = totalCount - passCount - failCount;
~~~

~~~java
batch.setActualUnits(Math.toIntExact(summary.getPassCount()));
batch.setDefectUnits(Math.toIntExact(summary.getFailCount()));
~~~

## 6. PPT에 바로 넣을 6개 슬라이드

### 슬라이드 1 · 개인 담당 역할 — 생산 데이터 조회와 사용자 인증

- **핵심 메시지** · 공정 데이터를 LOT와 실행 ID로 연결했고 로그인 식별 기준을 사원번호로 변경했다.
- **PPT 삽입 문구**
  - LOT별 5단계 공정 상태와 센서 이력을 조립하는 대시보드 API 구현 이력
  - 포장 차트의 선택 조회 조건 및 15분 집계 연동
  - 사원번호 기반 로그인, 세션의 사용자·역할 문맥 제공
- **코드 또는 도식** · 개인 사례 3개에 981ad4a, e58bccb, e6339b8·aadd8b0을 각주로 표기. 첫 사례에는 ‘이후 제거된 구현’ 표기.
- **발표 설명** · 당시 요청 모델, 레코드 연결 방법과 응답 범위를 설명한다. 현재 팀의 KPI 통합과 공정 전이 정책은 시스템 전체의 맥락으로 소개한다.

### 슬라이드 2 · 제조공정 및 데이터 흐름 — LOT에서 실행과 제품으로

- **핵심 메시지** · LOT는 생산의 범위이며 실행 ID는 센서·검사 기록을 연결하는 작업의 범위다.
- **PPT 삽입 문구**
  - LOT → 원료 칭량 → 가열/혼합 → 냉각 → 벌크 검사 → 최종 포장 검사
  - execution_id로 해당 실행의 계측·검사·알람을 추적
  - previous_execution_id로 이전 실행과 후속 실행 연결
- **코드 또는 도식** · 상단에 5단계 공정 화살표. 하단에 batches 1→N process_execution, 실행 1→N sensor_telemetry·bulk_qc·filling_packaging·anomaly_event를 배치한다. 실행 간 링크에 previous_execution_id를 붙인다.
- **발표 설명** · 개인의 과거 대시보드는 LOT로 실행을 읽고 실행 ID 집합으로 센서를 읽었다. 현재 팀 시스템은 실행 이력과 이전 실행 링크로 작업의 발생 순서를 저장한다. LOT KPI와 실행별 마감의 집계 범위 차이를 예로 든다.

### 슬라이드 3 · 핵심 비즈니스 로직 — 작업 종료 후 다음 단계 판단

- **핵심 메시지** · 팀 구현은 공정의 종료 기록과 다음 단계의 진행 조건을 따로 관리한다.
- **PPT 삽입 문구**
  - 진행중 실행 검증 → 공정별 계측 판정 → 종료 시간과 소요시간 저장
  - 주의·심각 알람 조치 및 벌크 QC 판정에 따라 다음 단계 보류
  - 재개 요청에서 진행 조건 재평가 및 이미 생성된 후속 실행 반환
- **코드 또는 도식** · 추천 코드 4번. 순서도는 ‘진행중 여부 → 최종 포장이면 전 제품 판정 검증 → 측정 규칙 적용 → 알람·QC 조건 → 보류 / 다음 실행 생성 / LOT 마감’으로 구성한다. 보류에서 resume 경로를 연결한다.
- **발표 설명** · 벌크와 포장의 주의 알람은 확인이 필요하고 모든 공정의 심각 알람은 조치완료와 조치 내용이 필요하다. 마감에서 실제 공정 종료시각을 LOT에 쓰는 이유와 finish 재호출, resume 재호출의 처리 차이를 설명한다.

### 슬라이드 4 · 백엔드 및 데이터 설계 — 요청 목적에 따른 조회 모델

- **핵심 메시지** · 목록, 추이, KPI, 쓰기 판단은 각 API에서 필요한 필드와 범위를 명확히 한다.
- **PPT 삽입 문구**
  - Controller 파라미터 바인딩 → Service 검증·가공 → Repository 조건 검색·집계
  - 차트는 시간·LOT별 집계, KPI는 선택 LOT·전체 조건부 COUNT
  - 실행·제품 변경은 트랜잭션 안에서 LOT를 먼저 잠금
- **코드 또는 도식** · 추천 코드 3번의 15분 SQL과 Chart_Dto, 팀 KPI Projection을 나란히 배치. 계층 아래에 batch_id 및 execution_id 관계를 짧게 표시.
- **발표 설명** · 동일 포장 데이터라도 숫자의 쓰임에 따라 모집단이 달라진다. 일별·시간별 그룹과 LOT 내 15분 그룹의 조건 차이, DB 집계와 목록 페이지 조회를 각각 분리한 방식을 설명한다. 현재 KPI 통합은 팀 이력으로 표시한다.

### 슬라이드 5 · 기술적 설계 개선 — 이름 조회에서 사원번호 식별로

- **핵심 메시지** · 로그인 입력 키를 바꾸면서 조회 기준과 세션의 로그인 판단도 함께 바꿨다.
- **PPT 삽입 문구**
  - AS-IS · 사용자 이름 입력 → findByUserName
  - TO-BE · 사원번호 입력 → findById → 세션 사용자 ID로 로그인 판단
  - 결과 · API, 조회, 세션의 사용자 식별 기준을 사원번호로 통일
- **코드 또는 도식** · aadd8b0 전후 흐름도와 추천 코드 2번. 현재 /me 응답 필드는 이름·역할임을 발표 노트에 표기.
- **발표 설명** · 이름의 중복 가능성은 설계 선택을 설명하는 가설이다. 장애 사례를 확인할 운영 기록은 확보되지 않았다. 기존 e6339b8에 있던 로그인 기능과 aadd8b0에서 바뀐 식별 및 조회 방식을 각각 설명한다. 이후 입력 처리의 팀 변경과 공정별 API 인가의 브랜치 차이를 필요할 때 언급한다.

### 슬라이드 6 · 프로젝트 회고 — 집계 정의와 공정·권한 경계

- **핵심 메시지** · 생산 현황의 숫자와 사용자의 역할을 실제 업무 규칙과 연결하며 데이터 경계의 중요성을 배웠다.
- **PPT 삽입 문구**
  - LOT·실행·제품별 키로 추적 범위를 나누고, 필요한 응답 모델로 조립
  - 차트·KPI의 미판정 정의와 목록·요약의 필터 범위를 정렬할 여지
  - 상태 전이와 권한 정책을 통합 테스트로 검증하는 방향
- **코드 또는 도식** · 현재 차트·KPI·마감이 미판정을 어떻게 다루는지 표로 표시하고, 테스트 사례 3개를 표시한다. 예시는 미판정 1건의 LOT 마감 보류, 같은 실행의 resume 재호출, 역할 기준 외의 공정 요청 검증이다.
- **발표 설명** · 과거 대시보드는 존재 여부로 공정 상태를 만들었기 때문에 완료된 실행의 상태를 읽는 방식과 비교할 수 있다. 실제 개선 순서는 배포 기준 브랜치 확정, 집계 정의 합의, 종료·재개·권한의 통합 테스트, 실행계획·payload 크기 측정으로 제안한다.

## 7. 제출 전 확인할 항목

1. hsyonii가 본인 Git 계정인지, 커밋에 포함되지 않은 공동 작업과 배포 반영 범위가 무엇인지 확인한다.
2. 최종 평가 대상이 현재 hsyonii 워킹트리인지 origin/main인지 선택한다. 공정 대시보드의 구현 이력과 현행 API, 역할 정책의 브랜치 차이를 발표 자료에서 표시한다.
3. 25e855d의 제거 원인은 당시 빌드 로그나 팀 논의로 확인한다. 증거가 확보되면 트러블슈팅 슬라이드에 증상·원인·수정·검증을 추가할 수 있다.
4. 미판정 데이터의 품질 지표 포함 여부, 목록 요약의 기대 필터, DTO Projection 매핑, 동일 LOT 경합과 브라우저 호출 횟수는 실행 환경에서 확인한다. 검증 전 포트폴리오 성과는 API 응답 구조와 변경 기록으로 한정한다.

