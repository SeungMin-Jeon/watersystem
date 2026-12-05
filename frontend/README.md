# frontend

수도 검침 웹앱의 화면(React + Vite + TypeScript + Tailwind CSS v4)이에요.
프로젝트 소개와 실행 방법은 [루트 README](../README.md)를 보세요.

```bash
npm install
npm run dev     # http://localhost:5173, /api 는 8080 서버로 넘겨요
npm run build
npm run lint
```

- 화면 문구는 `src/texts.ts` 한 곳에 둬요 (D-017).
- 색·글자 크기 같은 디자인 값은 `src/index.css`의 `@theme`에 둬요 (D-024).
