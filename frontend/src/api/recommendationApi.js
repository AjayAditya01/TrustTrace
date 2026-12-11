import axiosClient from './axiosClient';

export const recommendationApi = {
  getRecommendations: async (refresh = false) => {
    const response = await axiosClient.get('/recommendations', {
      params: { refresh }
    });
    return response.data;
  },

  refreshRecommendations: async () => {
    const response = await axiosClient.post('/recommendations/refresh');
    return response.data;
  }
};
