import axiosClient from './axiosClient';

export const studyPlannerApi = {
  getPlans: async () => {
    const response = await axiosClient.get('/study-plans');
    return response.data;
  },

  getTimeline: async () => {
    const response = await axiosClient.get('/study-plans/timeline');
    return response.data;
  },

  createPlan: async (payload) => {
    const response = await axiosClient.post('/study-plans', payload);
    return response.data;
  },

  rebalancePlan: async (planId, payload) => {
    const response = await axiosClient.put(`/study-plans/${planId}/rebalance`, payload);
    return response.data;
  },

  completeSession: async (planId, sessionId, actualMinutes) => {
    const body = actualMinutes ? { actualMinutes: Number(actualMinutes) } : {};
    const response = await axiosClient.put(
      `/study-plans/${planId}/sessions/${sessionId}/complete`,
      body
    );
    return response.data;
  },

  rescheduleSession: async (planId, sessionId, scheduledDate) => {
    const response = await axiosClient.put(
      `/study-plans/${planId}/sessions/${sessionId}/reschedule`,
      { scheduledDate }
    );
    return response.data;
  },

  skipSession: async (planId, sessionId) => {
    const response = await axiosClient.put(
      `/study-plans/${planId}/sessions/${sessionId}/skip`
    );
    return response.data;
  },

  deletePlan: async (planId) => {
    const response = await axiosClient.delete(`/study-plans/${planId}`);
    return response.data;
  }
};
