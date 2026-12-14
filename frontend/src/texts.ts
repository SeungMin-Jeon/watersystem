// 화면에 나오는 모든 문구는 이 파일에서만 관리한다. 컴포넌트에 문구를 직접 적지 않는다 (D-017).
// 아파트마다 달라지는 값(이름, 단위, 기한)은 문구가 아니라 서버 설정(D-005)이므로 여기에 두지 않고 자리만 둔다.
// 말투는 해요체, 쉬운 말. 오류는 "무슨 일인지 + 어떻게 하면 되는지" (docs/design.md 3장)
export const texts = {
  /** 브라우저 탭 제목. 아파트 이름은 서버 설정에서 받는다 (받기 전에는 이름 없이) */
  appTitle: (apartmentName?: string) => (apartmentName ? `${apartmentName} 수도 검침` : '수도 검침'),

  /** 서버에서 처음 정보를 받아 오지 못했을 때 */
  loadFailed: {
    title: '화면을 불러오지 못했어요',
    body: '서버와 연결되지 않았어요. 인터넷이 되는지 확인하고 다시 불러와 주세요.',
    retry: '다시 불러오기',
  },

  /** R1 로그인 (D-025) */
  login: {
    eyebrow: (apartmentName: string) => `${apartmentName} 수도 검침`,
    titleResident: '어느 집인지 알려 주세요',
    titleStaff: '직원 아이디로 들어가요',
    buildingLegend: '동',
    buildingOption: (buildingName: string) => `${buildingName}동`,
    unitLabel: '호수',
    unitSuffix: '호',
    loginIdLabel: '아이디',
    passwordLabel: '비밀번호',
    passwordShow: '보기',
    passwordHide: '숨기기',
    // 비밀번호 찾기 기능이 없는 이유(D-020)를 미리 알려, 잊어도 당황하지 않게 한다
    passwordHint: '비밀번호를 잊었다면 관리사무소에 말씀해 주세요. 새로 만들어 드려요.',
    switchToStaff: '경비실·관리사무소 직원이에요',
    switchToResident: '입주민이에요',
    submit: '로그인',
    submitBusy: '확인하고 있어요…',
    errors: {
      buildingRequired: '몇 동인지 눌러 주세요.',
      unitRequired: '호수를 숫자로 적어 주세요. 예: 501',
      loginIdRequired: '아이디를 적어 주세요.',
      passwordRequired: '비밀번호를 적어 주세요.',
      badCredentialsResident: '동, 호수, 비밀번호 중에 맞지 않는 것이 있어요. 한 번 더 확인해 주세요.',
      badCredentialsStaff: '아이디나 비밀번호가 맞지 않아요. 한 번 더 확인해 주세요.',
      // 잠근 이유를 말해 준다 (철학 ④). 벌이 아니라 집을 지키려는 것임을 알면 기다릴 수 있다
      locked: (minutes: number) =>
        `비밀번호가 여러 번 틀려서 ${minutes}분 동안 잠가 두었어요. 다른 사람이 함부로 들어오지 못하게 하려는 거예요. ${minutes}분 뒤에 다시 해 주세요.`,
      disabled: '지금은 쓸 수 없는 계정이에요. 관리사무소에 말씀해 주세요.',
      network: '서버와 연결되지 않았어요. 인터넷이 되는지 확인하고 다시 눌러 주세요.',
    },
  },

  /** P2 비밀번호 변경 (D-021, D-027). 꼭 바꿔야 할 때와 스스로 바꿀 때 함께 쓴다 */
  passwordChange: {
    titleRequired: '새 비밀번호를 만들어 주세요',
    titleVoluntary: '비밀번호를 바꿔요',
    // 왜 바꿔야 하는지 (철학 ④)
    bodyRequired: '처음 받은 비밀번호는 관리사무소도 알고 있어요. 나만 아는 비밀번호로 바꾸면 계속 쓸 수 있어요.',
    currentLabel: '지금 비밀번호',
    currentHintRequired: '관리사무소에서 받은 비밀번호예요.',
    newLabel: '새 비밀번호',
    // 규칙을 틀린 뒤에 알려 주지 않고 적기 전에 미리 보여 준다
    newHint: (minLength: number) =>
      `${minLength}자 이상으로 만들어 주세요. 111111, 123456처럼 쉬운 것이나 아이디·호수가 들어간 것은 쓸 수 없어요.`,
    confirmLabel: '새 비밀번호 한 번 더',
    show: '보기',
    hide: '숨기기',
    submit: '비밀번호 바꾸기',
    submitBusy: '바꾸고 있어요…',
    cancel: '바꾸지 않고 돌아가기',
    // 꼭 바꿔야 하는 화면에서 나갈 길. 지금 바꿀 수 없는 사정이 있을 수 있다
    logoutInstead: '지금은 바꾸지 않고 로그아웃할게요',
    done: '비밀번호를 바꿨어요. 다음에 들어올 때는 새 비밀번호를 적어 주세요.',
    errors: {
      currentRequired: '지금 비밀번호를 적어 주세요.',
      newRequired: '새 비밀번호를 적어 주세요.',
      confirmRequired: '새 비밀번호를 한 번 더 적어 주세요.',
      confirmMismatch: '위에 적은 새 비밀번호와 달라요. 한 번 더 적어 주세요.',
      currentMismatch: '지금 비밀번호가 맞지 않아요. 한 번 더 확인해 주세요.',
      sameAsCurrent: '지금 비밀번호와 같아요. 다른 비밀번호로 만들어 주세요.',
      tooShort: (minLength: number) => `너무 짧아요. ${minLength}자 이상으로 만들어 주세요.`,
      tooLong: '너무 길어요. 조금 짧게 만들어 주세요.',
      // 거절만 하지 않고 왜 안 되는지 말해 준다 (철학 ④)
      repeated: '같은 글자만 되풀이하면 다른 사람이 쉽게 맞힐 수 있어요. 다른 글자를 섞어 주세요.',
      sequential: '123456처럼 차례대로 이어지면 다른 사람이 쉽게 맞힐 수 있어요. 순서를 섞어 주세요.',
      containsAccountInfo: '아이디나 호수가 들어 있으면 다른 사람이 쉽게 맞힐 수 있어요. 빼고 만들어 주세요.',
      network: '서버와 연결되지 않았어요. 인터넷이 되는지 확인하고 다시 눌러 주세요.',
    },
  },

  /** 동·호수 표시 (가동 501호) */
  unitName: (buildingName: string, unitNo: string) => `${buildingName}동 ${unitNo}호`,

  /** 누가 적었는지 (D-010). 입주민 화면(P3·P4)과 관리자 화면이 함께 쓴다 */
  writtenBy: {
    RESIDENT: '내가 적음',
    OFFICE_PROXY: '관리사무소가 대신 적음',
    OFFICE_EDITED: '관리사무소가 고침',
    AUTO: '자동으로 적힘',
    BASELINE: '처음 등록한 숫자',
  },

  /** P3 검침값 입력 (입주민 첫 페이지, D-027) */
  reading: {
    loading: '이번 달 정보를 불러오고 있어요…',
    loadFailed: '이번 달 정보를 불러오지 못했어요. 인터넷이 되는지 확인하고 다시 불러와 주세요.',
    retry: '다시 불러오기',

    // 1. 숫자 적기
    titleEnter: '계량기 숫자를 그대로 적어 주세요',
    deadline: (monthDay: string, daysLeft: number) =>
      daysLeft <= 0 ? `오늘(${monthDay})까지 적어 주세요` : `${monthDay}까지 적어 주세요 · ${daysLeft}일 남았어요`,
    previousLabel: (month: string) => `지난달(${month})에 적은 숫자`,
    // 왜 지난달 숫자를 보여 주는지 (철학 ④)
    previousReason: '잘못 읽었는지 바로 견줘 볼 수 있게 함께 보여 드려요.',
    meterLabel: (digits: number) => `계량기 숫자 ${digits}자리`,
    meterHint: '숫자창을 누르면 숫자 자판이 나와요. 앞자리가 0이면 0도 적어 주세요.',
    // 적는 날 전·기한 지남: 숫자창은 남기고 흐리게 (D-040). 화면 읽기 프로그램이 읽는 이름
    meterLocked: (digits: number) => `계량기 숫자 ${digits}자리, 지금은 적을 수 없어요`,
    submitEnter: '다 적었어요',
    errors: {
      incomplete: (digits: number) => `${digits}칸을 모두 채워 주세요.`,
      network: '서버와 연결되지 않았어요. 인터넷이 되는지 확인하고 다시 눌러 주세요.',
      invalid: '계량기에 나올 수 없는 숫자예요. 한 번 더 확인해 주세요.',
      notOpen: '지금은 적는 기간이 아니에요. 화면을 새로 불러왔어요.',
      enteredByOffice: '관리사무소가 이번 달 숫자를 적었어요. 고쳐야 하면 관리사무소에 말씀해 주세요.',
    },

    // 2. 확인 (팝업이 아니라 같은 페이지 전체, D-027)
    titleConfirm: (digits: string) => `${digits} 맞나요?`,
    confirmBody: '계량기 숫자창과 한 번 더 견줘 보세요.',
    // 막지 않는다 (D-012). 이유와 함께 "그대로 내도 된다"를 말해 준다
    decreased: (previous: string) =>
      `지난달(${previous})보다 작아요. 다시 한번 봐 주세요. 맞다면 그대로 내도 괜찮아요.`,
    retype: '다시 적기',
    submitConfirm: '맞아요, 낼게요',
    submitBusy: '내고 있어요…',

    // 3. 냈어요
    titleDone: '이번 달 숫자를 냈어요',
    titleDoneByOffice: '관리사무소가 이번 달 숫자를 적었어요',
    titleDoneAuto: '기한이 지나 이번 달 숫자가 자동으로 적혔어요',
    submittedAt: (dateTime: string) => `${dateTime}에 냈어요`,
    updatedAt: (dateTime: string) => `${dateTime}에 고쳤어요`,
    canEditUntil: (monthDay: string) => `기한(${monthDay})까지 고칠 수 있어요.`,
    edit: '고치기',
    cancelEdit: '고치지 않고 돌아가기',
    needsReview: '지난달보다 작은 숫자라 관리사무소가 한 번 살펴볼 거예요. 맞게 적었다면 그대로 두셔도 돼요.',
    closedWithValue: '기한이 지나 고칠 수 없어요. 고쳐야 하면 관리사무소에 말씀해 주세요.',
    officeWritten: '관리사무소가 적은 숫자예요. 고쳐야 하면 관리사무소에 말씀해 주세요.',

    // 적는 기간이 아닐 때
    titleBeforeOpen: '아직 적는 날이 아니에요',
    opensOn: (monthDay: string) => `${monthDay}부터 적을 수 있어요.`,
    noPeriod: '관리사무소가 이번 달 적는 날을 정하면 적을 수 있어요.',
    titleMissed: '이번 달 숫자를 내지 못했어요',
    missed: (monthDay: string) => `기한(${monthDay})이 지났어요. 관리사무소에 말씀해 주세요.`,
    // 자동 부과를 미리 알려 준다 (D-004). 갑자기 늘어난 숫자에 놀라지 않게
    penaltyNotice: (monthDay: string, amount: number) =>
      `말씀이 없으면 ${monthDay}에 지난달 숫자에 ${amount}을 더한 값이 자동으로 적혀요.`,

    // 아래쪽 글자 버튼
    history: '올해 기록 보기',
    changePassword: '비밀번호 바꾸기',
  },

  /** P4 올해 기록 (입주민, D-027) */
  history: {
    titleThisYear: '올해 기록',
    titleYear: (year: number) => `${year}년 기록`,
    body: '달마다 적은 숫자와 그달 쓴 물의 양이에요.',
    loadFailed: '기록을 불러오지 못했어요. 인터넷이 되는지 확인하고 다시 불러와 주세요.',
    usage: (amount: number, unitLabel: string) => `${amount}${unitLabel} 썼어요`,
    autoAdded: (amount: number) => `${amount} 더해졌어요`,
    notYet: '아직 안 냈어요',
    missing: '기록이 없어요',
    needsReview: '지난달보다 작아 관리사무소가 살펴보고 있어요',
    empty: '이 해에는 기록이 없어요.',
    earlier: (year: number) => `${year}년 기록 보기`,
    later: (year: number) => `${year}년 기록 보기`,
    back: '이번 달 숫자 보기',
  },

  /** P5 세대 현황 (경비원 첫 페이지, D-027) */
  guard: {
    eyebrow: (month: string, deadline: string) => `${month} 검침 · ${deadline}까지`,
    eyebrowNoPeriod: (month: string) => `${month} 검침`,
    titleTodo: (building: string, count: number) => `${building}동에 아직 안 적은 집 ${count}곳이에요`,
    titleAllDone: (building: string) => `${building}동은 모두 적었어요`,
    titleDone: (building: string, count: number) => `${building}동에서 적은 집 ${count}곳이에요`,
    progress: (total: number, submitted: number) => `${total}집 중 ${submitted}집 적었어요`,
    whole: (total: number, submitted: number, percent: number) => `아파트 전체 ${total}집 중 ${submitted}집 (${percent}%)`,
    loadedAt: (time: string) => `${time}에 불러온 내용이에요`,
    buildingLegend: '동',
    viewLegend: '볼 집',
    viewTodo: (count: number) => `안 적은 집 ${count}`,
    viewDone: (count: number) => `적은 집 ${count}`,
    floor: (floor: number) => `${floor}층`,
    floorAllDone: '모두 적었어요',
    floorNoneDone: '아직 없어요',
    unit: (unitNo: string) => `${unitNo}호`,
    refresh: '다시 불러오기',
    refreshBusy: '불러오고 있어요…',
    noPeriod: '관리사무소가 아직 이번 달 적는 날을 정하지 않았어요.',
    loadFailed: '목록을 불러오지 못했어요. 인터넷이 되는지 확인하고 다시 불러와 주세요.',
  },

  /** P6 검침 현황 (관리자 첫 페이지, D-027) */
  admin: {
    eyebrow: (month: string) => `${month} 검침 현황`,
    title: (total: number, submitted: number) => `${total}집 중 ${submitted}집이 적었어요`,
    titleNoPeriod: (month: string) => `${month}에는 적는 날이 정해지지 않았어요`,
    period: (opens: string, deadline: string) => `적는 기간 ${opens} ~ ${deadline}`,
    loadedAt: (time: string) => `${time}에 불러온 내용이에요`,
    refresh: '다시 불러오기',
    refreshBusy: '불러오고 있어요…',
    earlier: (month: string) => `‹ ${month} 보기`,
    later: (month: string) => `${month} 보기 ›`,
    thisMonth: '이번 달로 돌아가기',
    accounts: '계정 관리',
    todoCard: '안 적은 집',
    todoCount: (count: number) => `${count}곳`,
    todoDue: (days: number) => (days > 0 ? `기한까지 ${days}일 남았어요` : days === 0 ? '오늘이 기한이에요' : '기한이 지났어요'),
    reviewCard: '확인할 값',
    reviewCount: (count: number) => `${count}곳`,
    reviewHint: '지난달보다 작아지는 등 살펴볼 값이에요',
    autoCard: '자동 부과',
    autoPlanned: (amount: number | null) => `이날 안 적은 집에 지난 값 + ${amount ?? 0}이 적혀요`,
    autoDone: (count: number) => `${count}곳`,
    autoDoneHint: (amount: number | null) => `안 적은 집에 지난 값 + ${amount ?? 0}이 적혔어요`,
    autoOff: '쓰지 않아요',
    showList: '목록에서 보기',
    buildingsTitle: '동별 현황',
    buildingProgress: (building: string, total: number, submitted: number) =>
      `${building}동 ${total}집 중 ${submitted}집`,
    listTitle: '세대 목록',
    statusLegend: '상태',
    status: {
      all: (n: number) => `전체 ${n}`,
      todo: (n: number) => `안 냄 ${n}`,
      done: (n: number) => `냄 ${n}`,
      review: (n: number) => `확인 필요 ${n}`,
      auto: (n: number) => `자동 부과 ${n}`,
    },
    buildingLegend: '동',
    buildingAll: '전체',
    search: '호수 찾기',
    searchHint: '앞자리만 적어도 찾아요 (5 → 5층)',
    showing: (n: number) => `${n}집을 보고 있어요`,
    none: '맞는 집이 없어요.',
    columns: {
      unit: '동·호수',
      value: '이번 값',
      previous: '지난 값',
      usage: '쓴 양',
      writtenBy: '누가 적었나',
      status: '상태',
    },
    unit: (building: string, unitNo: string) => `${building}동 ${unitNo}호`,
    notSubmitted: '안 냄',
    submitted: '냄',
    auto: '자동 부과',
    reviewReason: {
      DECREASED: '확인 필요: 작아짐',
      LARGE_JUMP: '확인 필요: 많이 늘어남',
      ROLLOVER: '확인 필요: 한 바퀴 돎',
    },
    /** 관리자 눈으로 본 "누가 적었나" (입주민 화면의 "내가 적음" 대신) */
    writtenBy: {
      RESIDENT: '입주민',
      OFFICE_PROXY: '관리사무소가 대신',
      OFFICE_EDITED: '관리사무소가 고침',
      AUTO: '자동',
      BASELINE: '처음 등록',
    },
    noPeriod: '이 달은 회차가 없어 보여 줄 기록이 없어요.',
    loadFailed: '현황을 불러오지 못했어요. 인터넷이 되는지 확인하고 다시 불러와 주세요.',
  },

  /** P7 세대 상세 (관리자, D-027) */
  unitDetail: {
    back: '‹ 검침 현황으로',
    eyebrow: '세대 상세',
    title: (building: string, unitNo: string) => `${building}동 ${unitNo}호`,
    resident: (loginId: string) => `입주민 아이디 ${loginId}`,
    monthsTitle: '달마다 기록',
    historyTitle: '변경 이력',
    historyBody: '관리사무소가 대신 적거나 고친 일, 입주민이 적은 일이 모두 남아요. 지우거나 고칠 수 없어요.',
    historyEmpty: '아직 남은 이력이 없어요.',
    month: (label: string) => label,
    notSubmitted: '기록 없음',
    usage: (amount: number, unitLabel: string) => `${amount}${unitLabel} 썼어요`,
    autoAdded: (amount: number) => `${amount} 더해졌어요`,
    needsReview: {
      DECREASED: '확인 필요: 지난달보다 작아요',
      LARGE_JUMP: '확인 필요: 갑자기 많이 늘었어요',
      ROLLOVER: '확인 필요: 계량기가 한 바퀴 돌았어요',
    },
    resolved: '확인했어요',
    proxy: '대신 적기',
    edit: '고치기',
    resolve: '확인 완료로 표시',
    resolveBusy: '표시하고 있어요…',
    valueLabel: (digits: number) => `계량기 숫자 (${digits}자리)`,
    valueHint: '앞자리 0은 빼도 돼요',
    reasonEdit: '고친 까닭 (꼭 적어 주세요)',
    reasonProxy: '메모 (적지 않아도 돼요)',
    reasonHintEdit: '변경 이력에 남아요. 예: 자리를 잘못 적음, 계량기 다시 확인',
    reasonHintProxy: '예: 종이로 받음, 전화로 받음',
    save: '저장하기',
    saveBusy: '저장하고 있어요…',
    cancel: '그만두기',
    saved: {
      proxy: (month: string) => `${month} 값을 대신 적었어요. 입주민 화면에 "관리사무소가 대신 적음"으로 보여요.`,
      edit: (month: string) => `${month} 값을 고쳤어요. 입주민 화면에 "관리사무소가 고침"으로 보여요.`,
      resolve: (month: string) => `${month} 값을 확인 완료로 표시했어요.`,
      unchanged: (month: string) => `${month} 값이 지금과 같아서 바꾸지 않았어요. 변경 이력에도 남기지 않았어요.`,
    },
    errors: {
      EMPTY: '숫자를 적어 주세요.',
      INVALID_VALUE: (digits: number) => `계량기 숫자는 ${digits}자리까지예요.`,
      REASON_REQUIRED: '고친 까닭을 적어 주세요.',
      NOTHING_TO_REVIEW: '이미 확인 완료로 표시된 값이에요. 다시 불러와 주세요.',
      NETWORK: '저장하지 못했어요. 인터넷이 되는지 확인하고 다시 눌러 주세요.',
    },
    action: {
      READING_CREATE: '입주민이 적음',
      READING_UPDATE: '값을 고침',
      PROXY_ENTRY: '대신 적음',
      READING_REVIEW: '확인 완료로 표시',
      PASSWORD_RESET: '비밀번호를 새로 만듦',
      ACCOUNT_UNLOCK: '잠금을 풂',
    },
    actor: {
      RESIDENT: '입주민',
      GUARD: '경비원',
      ADMIN: '관리자',
      SYSTEM: '자동',
    },
    change: (before: string, after: string) => `${before} → ${after}`,
    reason: (reason: string) => `까닭: ${reason}`,
    loadFailed: '세대 기록을 불러오지 못했어요. 인터넷이 되는지 확인하고 다시 들어와 주세요.',
    notFound: '없는 세대예요. 검침 현황에서 다시 골라 주세요.',
  },

  /** P8 계정 관리 (관리자, D-027) */
  accounts: {
    back: '‹ 검침 현황으로',
    eyebrow: '계정 관리',
    title: '비밀번호를 잊었거나 잠긴 분을 도와드려요',
    body: '비밀번호를 새로 만들면 임시 비밀번호가 한 번 보여요. 입주민은 그 비밀번호로 들어와 바로 새 비밀번호로 바꿔요.',
    kindLegend: '구분',
    kind: {
      all: (n: number) => `전체 ${n}`,
      locked: (n: number) => `잠긴 계정 ${n}`,
      staff: (n: number) => `직원 ${n}`,
    },
    buildingLegend: '동',
    buildingAll: '전체',
    search: '아이디나 호수 찾기',
    searchHint: '예: ga501, 501',
    showing: (n: number) => `${n}개를 보고 있어요`,
    none: '맞는 계정이 없어요.',
    columns: {
      loginId: '아이디',
      who: '세대·직원',
      status: '상태',
      lastLogin: '마지막 로그인',
      actions: '할 일',
    },
    unit: (building: string, unitNo: string) => `${building}동 ${unitNo}호`,
    role: { RESIDENT: '입주민', GUARD: '경비원', ADMIN: '관리자' },
    status: {
      locked: (time: string) => `잠김 (${time}까지)`,
      mustChange: '새 비밀번호로 바꾸기 전',
      failed: (n: number) => `비밀번호 ${n}번 틀림`,
      normal: '정상',
    },
    neverLoggedIn: '아직 없음',
    reset: '비밀번호 새로 만들기',
    unlock: '잠금 풀기',
    unlockBusy: '푸는 중…',
    confirmReset: (loginId: string) =>
      `${loginId}의 비밀번호를 새로 만들까요? 지금 비밀번호는 더 쓸 수 없고, 로그인해 있던 휴대폰·PC는 모두 로그아웃돼요.`,
    confirmYes: '새로 만들기',
    confirmBusy: '만들고 있어요…',
    cancel: '그만두기',
    temporaryTitle: (loginId: string) => `${loginId}의 임시 비밀번호`,
    temporaryBody:
      '입주민께 알려 드려 주세요. 이 비밀번호로 처음 들어오면 새 비밀번호로 바꾸게 돼요. 이 칸을 닫으면 다시 볼 수 없어요.',
    temporaryDone: '알려 드렸어요',
    unlocked: (loginId: string) => `${loginId}의 잠금을 풀었어요. 바로 다시 로그인할 수 있어요.`,
    errors: {
      SELF: '내 비밀번호는 여기서 만들 수 없어요. "비밀번호 바꾸기"로 바꿔 주세요.',
      NETWORK: '처리하지 못했어요. 인터넷이 되는지 확인하고 다시 눌러 주세요.',
    },
    loadFailed: '계정 목록을 불러오지 못했어요. 인터넷이 되는지 확인하고 다시 들어와 주세요.',
  },

  /** 경비원·관리자 페이지에서 목록을 아직 못 받았을 때의 제목 */
  signedInPending: {
    titleGuard: '경비원으로 들어왔어요',
    titleAdmin: '관리자로 들어왔어요',
  },

  /** 로그인 시간이 지나 로그인 화면으로 돌아왔을 때 */
  sessionExpired: '로그인한 지 오래되어 다시 들어와야 해요. 처음부터 다시 해 주세요.',

  logout: '로그아웃',
  logoutBusy: '로그아웃하고 있어요…',
} as const
