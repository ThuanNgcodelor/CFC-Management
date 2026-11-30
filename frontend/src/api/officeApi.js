import { baseApi } from './baseApi';
import { unwrapApiData } from './hrApiUtils';

const ROOT = '/office';
const get = async (path, { signal, params } = {}) => unwrapApiData(await baseApi.get(ROOT + path, { signal, params }));
const post = async (path, body) => unwrapApiData(await baseApi.post(ROOT + path, body));
const put = async (path, body) => unwrapApiData(await baseApi.put(ROOT + path, body));
const save = (path, id, body) => (id ? put(`${path}/${id}`, body) : post(path, body));
const document = (id, action = '') => `/documents/${id}${action}`;

export const officeApi = {
  config: (options) => get('/config', options),
  users: (q, options) => get('/users', { ...options, params: { q } }),
  defaultApprover: (params, options) => get('/default-approver', { ...options, params }),
  saveStorage: ({ id, ...body }) => save('/storages', id, body),
  members: (id, options) => get(`/storages/${id}/members`, options),
  saveMembers: ({ id, members }) => put(`/storages/${id}/members`, { members }),
  saveCatalog: ({ id, ...body }) => save('/catalogs', id, body),
  policies: (options) => get('/approval-policies', options),
  savePolicy: (body) => put('/approval-policies', body),
  delegations: (params, options) => get('/delegations', { ...options, params }),
  createDelegation: (body) => post('/delegations', body),
  revokeDelegation: (id) => post(`/delegations/${id}/revoke`),

  documents: (params, options) => get('/documents', { ...options, params }),
  detail: (id, options) => get(document(id), options),
  saveDocument: async ({ id, ...body }) => {
    if (!id) return post('/documents', body);
    await put(document(id), body);
    return id;
  },
  // action: submit | withdraw | approve | reject | revoke
  act: ({ id, action, ...body }) => post(document(id, `/${action}`), body),
  addPeople: ({ id, ...body }) => post(document(id, '/participants'), body),
  recordView: (id) => post(document(id, '/views')),
  setFavorite: ({ id, favorite }) => put(document(id, '/favorite'), { favorite }),
  comments: (id, params, options) => get(document(id, '/comments'), { ...options, params }),
  addComment: ({ id, ...body }) => post(document(id, '/comments'), body),
  addTask: ({ id, ...body }) => post(document(id, '/tasks'), body),
  setTask: ({ id, taskId, done }) => put(document(id, `/tasks/${taskId}/state`), { done }),
  upload: (id, files) => {
    const form = new FormData();
    files.forEach((file) => form.append('files', file));
    return post(document(id, '/attachments'), form);
  },
  removeFile: async ({ id, fileId }) => unwrapApiData(await baseApi.delete(ROOT + document(id, `/attachments/${fileId}`))),
  fileContent: (id, fileId, { download = false, signal } = {}) => baseApi.get(
    ROOT + document(id, `/attachments/${fileId}/content`),
    { params: { download }, responseType: 'blob', signal },
  ),
};
