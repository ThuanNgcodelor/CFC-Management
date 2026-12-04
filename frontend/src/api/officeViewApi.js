const root = `${import.meta.env.VITE_API_URL || 'http://localhost:8080/api/v1'}/office-view`;

// Deliberately independent of baseApi's login/refresh interceptors and cookies: this link must open
// without any CFCBase session, so it must never be redirected to /login on a 401.
async function officeViewRequest(path, { signal } = {}) {
  const response = await fetch(`${root}${path}`, { signal, cache: 'no-store', credentials: 'omit', referrerPolicy: 'no-referrer' });
  if (!response.ok) {
    let data;
    try { data = await response.json(); } catch { data = { message: 'Không mở được văn bản. Liên kết có thể đã hết hạn.' }; }
    const error = new Error(data.message); error.status = response.status; error.response = { data }; throw error;
  }
  return (await response.json()).data;
}

export const officeViewApi = {
  view: (token, signal) => officeViewRequest(`/${encodeURIComponent(token)}`, { signal }),
  attachmentUrl: (token, attachmentId) => `${root}/${encodeURIComponent(token)}/attachments/${encodeURIComponent(attachmentId)}`,
};
