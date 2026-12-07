import api from './api.js';

/**
 * TaskMatch Skill Service
 * Connects directly to backend SkillController (/api/skills).
 */
export const skillService = {
  /**
   * Fetch all available system skills.
   * @returns {Promise<Array<{ id: number, name: string, createdAt?: string, updatedAt?: string }>>}
   */
  async getSkills() {
    const data = await api.get('/api/skills');
    return Array.isArray(data) ? data : [];
  },

  /**
   * Fetch a specific skill by its ID.
   * @param {number} id
   * @returns {Promise<{ id: number, name: string, createdAt?: string, updatedAt?: string }>}
   */
  async getSkillById(id) {
    return api.get(`/api/skills/${id}`);
  },
};

export default skillService;
