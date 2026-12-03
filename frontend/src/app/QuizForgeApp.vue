<template>
  <main>
    <h1>QuizForge</h1>
    <p>项目处于初始化阶段。</p>
  </main>
</template>

<style>
:root {
  font-family: system-ui, sans-serif;
  color: #193632;
  background: #f3f6f1;
}

body {
  margin: 0;
}

main {
  box-sizing: border-box;
  display: grid;
  align-content: center;
  min-height: 100vh;
  max-width: 48rem;
  margin-inline: auto;
  padding: 2rem clamp(1.5rem, 6vw, 4rem);
}

h1 {
  margin: 0;
  font-size: clamp(2.75rem, 9vw, 5rem);
  line-height: 1.1;
  letter-spacing: -0.04em;
}

p {
  margin: 1rem 0 0;
  color: #48635b;
  font-size: 1.125rem;
  line-height: 1.6;
}
</style>
