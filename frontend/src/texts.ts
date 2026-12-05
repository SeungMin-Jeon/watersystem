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

  /** 로그인 다음 화면(R2·G2·A2)이 생기기 전까지의 자리 */
  signedInPending: {
    titleResident: (buildingName: string, unitNo: string) => `${buildingName}동 ${unitNo}호로 들어왔어요`,
    titleGuard: '경비원으로 들어왔어요',
    titleAdmin: '관리자로 들어왔어요',
    notReady: '다음 화면은 아직 만들고 있어요.',
    changePassword: '비밀번호 바꾸기',
  },

  /** 로그인 시간이 지나 로그인 화면으로 돌아왔을 때 */
  sessionExpired: '로그인한 지 오래되어 다시 들어와야 해요. 처음부터 다시 해 주세요.',

  logout: '로그아웃',
  logoutBusy: '로그아웃하고 있어요…',
} as const
