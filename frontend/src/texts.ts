// 화면에 나오는 모든 문구는 이 파일에서만 관리한다. 컴포넌트에 문구를 직접 적지 않는다.
// 아파트마다 달라지는 값(이름, 단위, 기한)은 문구가 아니라 서버 설정(D-005)이므로 여기에 두지 않는다.
export const texts = {
  appTitle: '욱일아파트 수도계량', // TODO: 설정 API가 생기면 서버의 apartment_name 으로 대체
  intro: '프론트엔드 세팅이 끝났습니다.',
  submitReading: '검침값 입력',
} as const
