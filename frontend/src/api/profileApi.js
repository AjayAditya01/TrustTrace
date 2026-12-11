import axiosClient from './axiosClient';

export const profileApi = {
  getProfile: async () => {
    const response = await axiosClient.get('/profile');
    return response.data;
  },

  updateProfile: async (profileData) => {
    const response = await axiosClient.put('/profile', profileData);
    return response.data;
  },

  getPreferences: async () => {
    const response = await axiosClient.get('/profile/preferences');
    return response.data;
  },

  updatePreferences: async (preferencesData) => {
    const response = await axiosClient.put('/profile/preferences', preferencesData);
    return response.data;
  },

  getAllNotes: async () => {
    const response = await axiosClient.get('/profile/notes');
    return response.data;
  },

  getNote: async (videoId) => {
    const response = await axiosClient.get(`/profile/notes/${videoId}`);
    return response.data.noteContent;
  },

  saveNote: async (videoId, noteContent) => {
    const response = await axiosClient.post(`/profile/notes/${videoId}`, { noteContent });
    return response.data;
  },

  deleteNote: async (videoId) => {
    const response = await axiosClient.delete(`/profile/notes/${videoId}`);
    return response.data;
  }
};
