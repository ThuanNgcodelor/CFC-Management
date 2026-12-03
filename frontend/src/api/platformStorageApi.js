import { baseApi } from './baseApi';
import { unwrapApiData } from './hrApiUtils';

const ROOT = '/admin/storage';

export const platformStorageApi = {
  status: async (options) => unwrapApiData(await baseApi.get(ROOT, options)),
  changeRoot: async (newRootPath) => unwrapApiData(await baseApi.post(`${ROOT}/change-root`, { newRootPath })),
};
