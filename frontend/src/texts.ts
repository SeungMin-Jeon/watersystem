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

  /** R7 비밀번호 변경 화면이 생기기 전까지의 자리 */
  passwordChangePending: {
    title: '새 비밀번호를 만들어 주세요',
    // 왜 바꿔야 하는지 (철학 ④)
    body: '처음 받은 비밀번호는 관리사무소도 알고 있어요. 나만 아는 비밀번호로 바꾸면 검침값을 적을 수 있어요.',
    notReady: '비밀번호를 바꾸는 화면은 아직 만들고 있어요.',
  },

  /** 로그인 다음 화면(R2·G2·A2)이 생기기 전까지의 자리 */
  signedInPending: {
    titleResident: (buildingName: string, unitNo: string) => `${buildingName}동 ${unitNo}호로 들어왔어요`,
    titleGuard: '경비원으로 들어왔어요',
    titleAdmin: '관리자로 들어왔어요',
    notReady: '다음 화면은 아직 만들고 있어요.',
  },

  logout: '로그아웃',
  logoutBusy: '로그아웃하고 있어요…',
} as const
