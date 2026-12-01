import { baseApi } from './baseApi';
import { unwrapApiData } from './hrApiUtils';

const BATCH_PAGE_SIZE = 20;
const ROW_PAGE_SIZE = 50;

function pageParams(params, defaultSize, maxSize) {
  return {
    ...params,
    page: Math.max(0, Number(params?.page) || 0),
    size: Math.min(Math.max(1, Number(params?.size) || defaultSize), maxSize),
  };
}

async function importWorkbook(file, dryRun, rowNumbers, options = {}) {
  const form = new FormData();
  form.append('file', file);
  const params = { dryRun };
  if (Array.isArray(rowNumbers)) {
    params.rowNumbers = rowNumbers;
  }
  const response = await baseApi.post('/hr/health-portal/import', form, {
    params,
    paramsSerializer: { indexes: null },
    signal: options.signal,
  });
  return unwrapApiData(response);
}

export const hrHealthPortalApi = {
  preview: (file, options = {}) => importWorkbook(file, true, null, options),

  confirm: (file, rowNumbers, options = {}) => importWorkbook(file, false, rowNumbers, options),

  getBatches: async (params = {}, options = {}) => {
    const response = await baseApi.get('/hr/health-portal/batches', {
      params: pageParams(params, BATCH_PAGE_SIZE, 200),
      signal: options.signal,
    });
    return unwrapApiData(response);
  },

  getBatchRows: async (batchId, params = {}, options = {}) => {
    const response = await baseApi.get(`/hr/health-portal/batches/${encodeURIComponent(batchId)}/rows`, {
      params: pageParams(params, ROW_PAGE_SIZE, 200),
      signal: options.signal,
    });
    return unwrapApiData(response);
  },
};
