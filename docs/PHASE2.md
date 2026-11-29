# Phase 2 진행 기록

최종 갱신 2026-11-29. 계획은 [ANDROID_PLAN.md](ANDROID_PLAN.md) 의 8장 Phase 2 를 따릅니다.
기준은 **최신 iOS `origin/main`** 입니다. 로컬 iOS 체크아웃은 4커밋 뒤처져 있어 `git show origin/main:<경로>` 로만 읽었고, iOS·서버는 고치지 않았습니다.

## 1. 만든 것

| 영역 | 내용 |
|---|---|
| 모듈 | `:feature:trips` (목록·상세·편집), `:core:model`·`:core:network`·`:core:data` 에 여행·일정·체크리스트·멤버·초대·장소 API 추가 |
| 내 여행 목록 | 다가오는 여행 카드, 지난 여행(밀어서 삭제·나가기), 길게 눌러 수정·삭제·나가기, 휴지통(30일, 되살리기), 삭제 뒤 4초 「되돌리기」 |
| 받은 초대 | 목록 맨 위 수락·거절 카드, 초대 코드 입력, 하단 '내 여행' 탭 배지(받은 초대 수) |
| 여행 만들기·수정 | 지역 자동완성, 날짜 선택, 멤버 고르기(만들면 초대를 보냄) |
| 여행 상세 | 표지 머리, 일정 / 준비 / 경비 / 멤버 세그먼트, 스크롤하면 접히는 위쪽 막대와 상태 표시줄 아이콘 색 |
| 일정 | 날짜별 타임라인, 일정 추가·수정(장소 검색), 선택해서 일괄 삭제 |
| 동선 지도 | Maps Compose 동선, 날짜 칩, 크게 보기, 장소 정보 시트(길찾기·구글 지도) |
| 준비 | 준비물·할 일, 진행률, 담당자, 밀어서 이름 수정·삭제, 추천 칩 |
| 멤버 | 방장 넘기기, 내보내기, 나가기, **초대**(친구 초대·링크로 초대·새 링크로 바꾸기), 수락 대기 목록과 초대 취소 |
| 실시간 | `tripChanged` 를 받아 보고 있는 화면을 다시 불러옴. 앱으로 돌아오면 다시 불러옴 |
| 공통 부품 | 시트, 스와이프 행, 당겨서 새로고침, 확인창, 토스트, 드롭다운 메뉴 (Phase 1 에서 넘긴 것) |

### 최신 iOS 에 맞춘 변경 (작업 중 발견)

- **멤버는 초대 방식**: 친구를 넣으면 바로 들어오지 않고, 받은 사람이 수락해야 멤버가 됩니다. 앱은 「○○님에게 초대를 보냈어요. 수락하면 멤버가 돼요」로 알려 줍니다
- **'동행' → '멤버'**: 화면 문구와 주석에서 모두 바꿨습니다 (코드에 '동행' 0건)

### iOS 와 다르게 한 것

- **위쪽 막대**: iOS 는 끝까지 투명하고 상태 표시줄 색을 시스템이 맞춥니다. Android 는 표지가 지나가면 막대를 배경색으로 채우고 제목을 띄우며, 아이콘 색을 직접 바꿉니다 (사진 위 흰색 → 본문 위 어두운색, 화면을 떠나면 원래대로)
- **날짜 선택**: iOS 의 기간 선택 시트(`DateRangePickerSheet`) 대신 Material 날짜 선택 창을 씁니다

## 2. 확인한 것

| 항목 | 결과 |
|---|---|
| 단위 테스트 | 24개 통과 (model 4 · network 7 · data 12 · designsystem 1) |
| 빌드 | `assembleDebug` 통과 |
| 에뮬레이터 (API 37, 로컬 서버) | 아래 캡처. 로컬 travelmate-api + docker 개발 DB, 심사용 계정으로 로그인 |

| 화면 | 캡처 |
|---|---|
| 내 여행 목록 | [list.png](phase2/list.png) |
| 상세 맨 위 / 접힌 막대 | [detail-top.png](phase2/detail-top.png) · [detail-collapsed.png](phase2/detail-collapsed.png) |
| 준비 탭 | [checklist.png](phase2/checklist.png) |
| 멤버 탭 / 초대 시트 | [members.png](phase2/members.png) · [invite-sheet.png](phase2/invite-sheet.png) |
| 탭 배지 | [tab-badge.png](phase2/tab-badge.png) |

2026-11-29 지도 키(`local.properties` 의 `travelmate.mapsApiKey`)를 넣고 동선 지도·크게 보기·날짜별 색 표시를 에뮬레이터에서 확인했습니다. CI 는 키 없이 빌드하며, 배포용 빌드를 CI 에서 만들 때 GitHub Secret 으로 넘깁니다.

에뮬레이터에서 직접 확인한 흐름:
- 초대 보내기 → 「수락 대기 중」 → 링크 공유창 → 대기 목록에서 취소
- 다른 계정이 보낸 초대 → 다른 탭에 있다가 앱으로 돌아오면 배지 1 → 목록 카드·배지 2 → 거절하면 둘 다 사라짐
- 상세에서 내리면 막대가 접히고, 올리면 펼쳐지고, 뒤로 가면 상태 표시줄 색이 원래대로

## 3. 아직 확인하지 못한 것

- **장소 자동완성**: 로컬 서버에 장소 API 키가 없어 지역 검색이 503 입니다. 운영 서버에서 확인합니다
- **iOS 와 함께 쓰기**: 같은 여행을 iOS·Android 가 동시에 고치는 시나리오는 Phase 7 에서 실기기로 확인합니다
- **실기기**: 휴대폰이 ADB 에 연결돼 있지 않아 이번 Phase 의 빌드는 설치하지 못했습니다

## 4. 다음 단계로 넘긴 것

| 항목 | iOS 위치 | 넘긴 곳 |
|---|---|---|
| 경비 탭 (지금은 「준비 중」 안내) | `ExpenseTab` 등 | Phase 3 |
| 탭 배지에 정산 할 일 수 더하기 (`settlementTodos`) | `TripInvitationBadge` | Phase 3 |
| 멤버 프로필에서 1:1 채팅·통화·신고·차단 | `TripDetailView` | Phase 4·5 |
| 알림함 | `NotificationInbox`·`NotificationsView` | Phase 6 |
| AI 일정 추천 | `AIPlannerView` | Phase 6 |
| 방금 만든 여행의 「함께 갈 사람이 있나요?」 카드 | `InviteSuggestionCard` | 필요하면 Phase 7 전에 |
| 기간 선택 시트 | `DateRangePickerSheet` | 필요하면 디자인 맞출 때 |
| 초대 링크로 앱 열기(딥링크로 초대 받기) | `RootView.claimPendingTripInvite` | 딥링크 작업과 함께 |
