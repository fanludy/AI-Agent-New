(() => {
  const page = document.querySelector('#articlePage');
  if (!page) return;
  const url = page.dataset.url;
  const csrf = document.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

  const escapeHtml = (value) => String(value ?? '').replace(/[&<>'"]/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;',"'":'&#39;','"':'&quot;'}[c]));
  const request = async (endpoint, body) => {
    const headers = {'Content-Type': 'application/json'};
    if (csrf && csrfHeader) headers[csrfHeader] = csrf;
    const response = await fetch(endpoint, {method: 'POST', headers, body: JSON.stringify(body)});
    const data = await response.json();
    if (!response.ok || data.status === 'error') throw new Error(data.message || '请求失败');
    return data;
  };

  document.querySelector('#ragForm')?.addEventListener('submit', async event => {
    event.preventDefault();
    const question = document.querySelector('#question').value.trim();
    const status = document.querySelector('#ragStatus');
    const answer = document.querySelector('#ragAnswer');
    const evidence = document.querySelector('#evidenceList');
    status.textContent = '正在生成 Query Embedding 并检索本文 Chunk…'; answer.textContent = ''; evidence.innerHTML = '';
    try {
      const data = await request('/api/rag/ask', {url, question});
      status.textContent = `检索完成 · Evidence ${data.evidence.length} 条`;
      answer.textContent = data.answer;
      evidence.innerHTML = data.evidence.map(item => `<article class="evidence-card"><div><b>Chunk ${item.chunkIndex}</b><span>similarity ${item.similarity}</span></div><p>${escapeHtml(item.text)}</p></article>`).join('');
    } catch (error) { status.textContent = ''; answer.textContent = error.message; answer.classList.add('error-text'); }
  });

  document.querySelectorAll('.api-action').forEach(button => button.addEventListener('click', async () => {
    const target = document.querySelector(`#${button.dataset.target}`);
    const original = button.textContent; button.disabled = true; button.textContent = '处理中…'; target.textContent = '';
    try { const data = await request(button.dataset.endpoint, {url}); target.textContent = data.result; }
    catch (error) { target.textContent = error.message; target.classList.add('error-text'); }
    finally { button.disabled = false; button.textContent = original; }
  }));
})();
