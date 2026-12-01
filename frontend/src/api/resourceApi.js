import { baseApi } from './baseApi';

export const resourceApi = {
  getRooms: async (options = {}) => {
    const response = await baseApi.get('/resources/rooms', {
      signal: options.signal,
    });
    return response.data.data;
  },

  getCars: async (options = {}) => {
    const response = await baseApi.get('/resources/cars', {
      signal: options.signal,
    });
    return response.data.data;
  },

  getVehicleTypes: async (options = {}) => {
    const response = await baseApi.get('/resources/vehicle-types', { signal: options.signal });
    return response.data.data;
  },

  // Quản trị phòng họp: thêm/sửa phòng. Không xóa, chuyển "Ngưng sử dụng" thay cho xóa.
  saveRoom: async ({ id, ...payload }) => {
    const response = id
      ? await baseApi.put(`/resources/rooms/${id}`, payload)
      : await baseApi.post('/resources/rooms', payload);
    return response.data.data;
  },

  // Quản trị xe: thêm/sửa xe và loại xe.
  saveCar: async ({ id, ...payload }) => {
    const response = id
      ? await baseApi.put(`/resources/cars/${id}`, payload)
      : await baseApi.post('/resources/cars', payload);
    return response.data.data;
  },

  createVehicleType: async (payload) => {
    const response = await baseApi.post('/resources/vehicle-types', payload);
    return response.data.data;
  },
};
