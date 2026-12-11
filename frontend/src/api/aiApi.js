import axiosClient from './axiosClient';

export const aiApi = {
  askStudyAssistant: async (payload) => {
    const response = await axiosClient.post('/ai/study', payload);
    return response.data;
  },

  explainCourse: async (payload) => {
    const response = await axiosClient.post('/ai/explain', payload);
    return response.data;
  }
};
