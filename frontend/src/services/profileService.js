import api from './api.js';

/**
 * TaskMatch Profile & Skill Service
 * Connects directly to backend UserProfileController (/api/profile)
 * and UserSkillController (/api/profile/skills).
 */

export const PROFICIENCY_LEVELS = Object.freeze([
  { value: 1, label: 'Beginner (Level 1)', short: 'Beginner' },
  { value: 2, label: 'Elementary (Level 2)', short: 'Elementary' },
  { value: 3, label: 'Intermediate (Level 3)', short: 'Intermediate' },
  { value: 4, label: 'Advanced (Level 4)', short: 'Advanced' },
  { value: 5, label: 'Expert (Level 5)', short: 'Expert' },
]);

export function getProficiencyLabel(level) {
  const match = PROFICIENCY_LEVELS.find((p) => p.value === Number(level));
  return match ? match.label : `Level ${level}`;
}

export function getProficiencyShort(level) {
  const match = PROFICIENCY_LEVELS.find((p) => p.value === Number(level));
  return match ? match.short : `Lvl ${level}`;
}

export const profileService = {
  /**
   * Fetch authenticated user's profile.
   * Returns null if 404 Not Found (profile does not exist yet).
   */
  async getMyProfile() {
    try {
      const data = await api.get('/api/profile');
      return data;
    } catch (err) {
      if (err.status === 404) {
        return null;
      }
      throw err;
    }
  },

  /**
   * Create an initial profile for the authenticated user.
   */
  async createProfile() {
    return api.post('/api/profile');
  },

  /**
   * Update basic profile information.
   * @param {{ firstName?: string, lastName?: string, phone?: string, location?: string, bio?: string }} payload
   */
  async updateBasicInfo(payload) {
    return api.put('/api/profile/basic', payload);
  },

  /**
   * Update professional profile information.
   * @param {{ yearsOfExperience?: number, currentJobTitle?: string, education?: string }} payload
   */
  async updateProfessionalInfo(payload) {
    return api.put('/api/profile/professional', payload);
  },

  /**
   * Get all skills associated with the authenticated user.
   */
  async getMySkills() {
    const data = await api.get('/api/profile/skills');
    return Array.isArray(data) ? data : [];
  },

  /**
   * Get all available system skills.
   */
  async getAvailableSkills() {
    const data = await api.get('/api/skills');
    return Array.isArray(data) ? data : [];
  },

  /**
   * Add a skill to the authenticated user's profile.
   * @param {number} skillId
   * @param {number} proficiency (1-5)
   */
  async addSkill(skillId, proficiency) {
    return api.post('/api/profile/skills', {
      skillId: Number(skillId),
      proficiency: Number(proficiency),
    });
  },

  /**
   * Update proficiency for an existing user skill.
   * @param {number} skillId
   * @param {number} proficiency (1-5)
   */
  async updateSkillProficiency(skillId, proficiency) {
    return api.put(`/api/profile/skills/${skillId}`, {
      proficiency: Number(proficiency),
    });
  },

  /**
   * Remove a skill from the authenticated user's profile.
   * @param {number} skillId
   */
  async removeSkill(skillId) {
    return api.delete(`/api/profile/skills/${skillId}`);
  },
};

export default profileService;
