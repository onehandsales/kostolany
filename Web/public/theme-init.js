// 첫 화면이 그려지기 전에 저장한 선택 또는 기기의 화면 모드를 적용한다.
(() => {
  let preference;
  try {
    preference = localStorage.getItem('kostolany-web-theme');
  } catch {
    // 저장소를 사용할 수 없어도 기기의 화면 모드로 페이지를 연다.
  }
  const explicit = preference === 'light' || preference === 'dark';
  const theme = explicit ? preference : (matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');
  document.documentElement.dataset.theme = theme;
  document.documentElement.dataset.themePreference = explicit ? preference : 'system';
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', theme === 'dark' ? '#121212' : '#ffffff');
})();
