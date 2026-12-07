import React, { useState } from 'react';
import Button from '../Button';
import ErrorMessage from '../ErrorMessage';
import profileService from '../../services/profileService';

/**
 * Predefined list of Indian Technology / Employment Locations & Remote
 * Sorted alphabetically.
 */
export const LOCATIONS = Object.freeze([
  'Ahmedabad',
  'Bengaluru',
  'Bhopal',
  'Bhubaneswar',
  'Chandigarh',
  'Chennai',
  'Coimbatore',
  'Delhi',
  'Gurugram',
  'Hyderabad',
  'Indore',
  'Jaipur',
  'Kochi',
  'Kolkata',
  'Lucknow',
  'Mangaluru',
  'Mumbai',
  'Mysuru',
  'Nagpur',
  'New Delhi',
  'Noida',
  'Patna',
  'Pune',
  'Remote',
  'Surat',
  'Thiruvananthapuram',
  'Vadodara',
  'Visakhapatnam',
]);

/**
 * BasicInfoForm Component
 * Edits personal contact and summary information via PUT /api/profile/basic.
 * Enforces:
 * - Phone number: exactly 10 numeric digits
 * - Location: controlled dropdown selection from predefined catalog
 */
export default function BasicInfoForm({ profile, onSaveSuccess, onCancel }) {
  const [formData, setFormData] = useState(() => {
    // Sanitize/extract digits for initial phone if present
    const rawPhone = profile?.phone || '';
    const digitsOnly = String(rawPhone).replace(/\D/g, '').slice(0, 10);

    return {
      firstName: profile?.firstName || '',
      lastName: profile?.lastName || '',
      phone: digitsOnly,
      location: profile?.location || '',
      bio: profile?.bio || '',
    };
  });

  const [validationErrors, setValidationErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  // Check if profile has a legacy location not in the approved catalog
  const hasCustomCurrentLocation = Boolean(
    profile?.location &&
    profile.location.trim() !== '' &&
    !LOCATIONS.includes(profile.location.trim())
  );

  const validate = () => {
    const errors = {};
    if (formData.firstName && formData.firstName.length > 50) {
      errors.firstName = 'First name must not exceed 50 characters';
    }
    if (formData.lastName && formData.lastName.length > 50) {
      errors.lastName = 'Last name must not exceed 50 characters';
    }

    // Phone validation: exactly 10 digits
    const phoneValue = (formData.phone || '').trim();
    if (!phoneValue || phoneValue.length !== 10 || !/^\d{10}$/.test(phoneValue)) {
      errors.phone = 'Phone number must contain exactly 10 digits.';
    }

    // Location validation: must select a non-placeholder location
    const locationValue = (formData.location || '').trim();
    if (!locationValue) {
      errors.location = 'Please select a location.';
    }

    if (formData.bio && formData.bio.length > 1000) {
      errors.bio = 'Bio must not exceed 1000 characters';
    }

    setValidationErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handlePhoneChange = (e) => {
    const raw = e.target.value;
    // Strip all non-digit characters and truncate to max 10 digits
    const digitsOnly = raw.replace(/\D/g, '').slice(0, 10);
    setFormData((prev) => ({ ...prev, phone: digitsOnly }));
    if (validationErrors.phone) {
      setValidationErrors((prev) => ({ ...prev, phone: null }));
    }
  };

  const handlePhonePaste = (e) => {
    e.preventDefault();
    const pastedText = e.clipboardData ? e.clipboardData.getData('text') : '';
    const digitsOnly = pastedText.replace(/\D/g, '').slice(0, 10);
    setFormData((prev) => ({ ...prev, phone: digitsOnly }));
    if (validationErrors.phone) {
      setValidationErrors((prev) => ({ ...prev, phone: null }));
    }
  };

  const handleLocationChange = (e) => {
    const { value } = e.target;
    setFormData((prev) => ({ ...prev, location: value }));
    if (validationErrors.location) {
      setValidationErrors((prev) => ({ ...prev, location: null }));
    }
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    if (validationErrors[name]) {
      setValidationErrors((prev) => ({ ...prev, [name]: null }));
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setServerError(null);

    if (!validate()) {
      return;
    }

    setIsSubmitting(true);
    try {
      const updatedProfile = await profileService.updateBasicInfo({
        firstName: formData.firstName.trim() || null,
        lastName: formData.lastName.trim() || null,
        phone: formData.phone.trim() || null,
        location: formData.location.trim() || null,
        bio: formData.bio.trim() || null,
      });

      onSaveSuccess(updatedProfile, 'Basic profile details updated successfully.');
    } catch (err) {
      const errorMsg =
        err?.data?.error ||
        err?.message ||
        'Failed to update basic profile information.';
      setServerError(errorMsg);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-4" noValidate>
      {serverError && (
        <ErrorMessage
          title="Update Error"
          message={serverError}
          onDismiss={() => setServerError(null)}
          className="text-xs mb-3"
        />
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        {/* First Name */}
        <div>
          <label htmlFor="basic-firstName" className="block text-xs font-semibold text-gray-700 mb-1">
            First Name
          </label>
          <input
            id="basic-firstName"
            name="firstName"
            type="text"
            maxLength={50}
            value={formData.firstName}
            onChange={handleChange}
            disabled={isSubmitting}
            placeholder="e.g. Jane"
            aria-invalid={Boolean(validationErrors.firstName)}
            aria-describedby={validationErrors.firstName ? 'basic-firstName-error' : undefined}
            className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900"
          />
          {validationErrors.firstName && (
            <p id="basic-firstName-error" role="alert" className="mt-1 text-2xs text-red-600">{validationErrors.firstName}</p>
          )}
        </div>

        {/* Last Name */}
        <div>
          <label htmlFor="basic-lastName" className="block text-xs font-semibold text-gray-700 mb-1">
            Last Name
          </label>
          <input
            id="basic-lastName"
            name="lastName"
            type="text"
            maxLength={50}
            value={formData.lastName}
            onChange={handleChange}
            disabled={isSubmitting}
            placeholder="e.g. Doe"
            aria-invalid={Boolean(validationErrors.lastName)}
            aria-describedby={validationErrors.lastName ? 'basic-lastName-error' : undefined}
            className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900"
          />
          {validationErrors.lastName && (
            <p id="basic-lastName-error" role="alert" className="mt-1 text-2xs text-red-600">{validationErrors.lastName}</p>
          )}
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        {/* Phone */}
        <div>
          <label htmlFor="basic-phone" className="block text-xs font-semibold text-gray-700 mb-1">
            Phone Number <span className="text-red-500" aria-hidden="true">*</span>
          </label>
          <input
            id="basic-phone"
            name="phone"
            type="tel"
            inputMode="numeric"
            pattern="[0-9]*"
            maxLength={10}
            required
            value={formData.phone}
            onChange={handlePhoneChange}
            onPaste={handlePhonePaste}
            disabled={isSubmitting}
            placeholder="e.g. 9876543210"
            aria-invalid={Boolean(validationErrors.phone)}
            aria-describedby={validationErrors.phone ? 'basic-phone-error' : 'basic-phone-help'}
            className={`w-full px-3 py-2 text-sm rounded-lg border ${
              validationErrors.phone
                ? 'border-red-300 focus:ring-red-500 focus:border-red-500'
                : 'border-gray-300 focus:ring-brand-500 focus:border-brand-500'
            } focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900`}
          />
          {validationErrors.phone ? (
            <p id="basic-phone-error" role="alert" className="mt-1 text-2xs text-red-600 flex items-center space-x-1">
              <span aria-hidden="true">⚠</span>
              <span>{validationErrors.phone}</span>
            </p>
          ) : (
            <p id="basic-phone-help" className="mt-1 text-2xs text-gray-600">
              Must be exactly 10 numeric digits.
            </p>
          )}
        </div>

        {/* Location */}
        <div>
          <label htmlFor="basic-location" className="block text-xs font-semibold text-gray-700 mb-1">
            Location / City <span className="text-red-500" aria-hidden="true">*</span>
          </label>
          <select
            id="basic-location"
            name="location"
            required
            value={formData.location}
            onChange={handleLocationChange}
            disabled={isSubmitting}
            aria-invalid={Boolean(validationErrors.location)}
            aria-describedby={validationErrors.location ? 'basic-location-error' : undefined}
            className={`w-full px-3 py-2 text-sm rounded-lg border ${
              validationErrors.location
                ? 'border-red-300 focus:ring-red-500 focus:border-red-500'
                : 'border-gray-300 focus:ring-brand-500 focus:border-brand-500'
            } focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900 bg-white`}
          >
            <option value="">Select your location</option>
            {hasCustomCurrentLocation && (
              <option value={profile.location}>
                {profile.location} (current)
              </option>
            )}
            {LOCATIONS.map((loc) => (
              <option key={loc} value={loc}>
                {loc}
              </option>
            ))}
          </select>
          {validationErrors.location && (
            <p id="basic-location-error" role="alert" className="mt-1 text-2xs text-red-600 flex items-center space-x-1">
              <span aria-hidden="true">⚠</span>
              <span>{validationErrors.location}</span>
            </p>
          )}
        </div>
      </div>

      {/* Bio */}
      <div>
        <div className="flex justify-between items-center mb-1">
          <label htmlFor="basic-bio" className="block text-xs font-semibold text-gray-700">
            Professional Bio / Summary
          </label>
          <span className="text-2xs text-gray-600 font-mono">
            {formData.bio.length}/1000
          </span>
        </div>
        <textarea
          id="basic-bio"
          name="bio"
          rows={3}
          maxLength={1000}
          value={formData.bio}
          onChange={handleChange}
          disabled={isSubmitting}
          placeholder="Brief overview of your background, career interests, and technical strengths..."
          aria-invalid={Boolean(validationErrors.bio)}
          aria-describedby={validationErrors.bio ? 'basic-bio-error' : undefined}
          className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900"
        />
        {validationErrors.bio && (
          <p id="basic-bio-error" role="alert" className="mt-1 text-2xs text-red-600">{validationErrors.bio}</p>
        )}
      </div>

      {/* Actions */}
      <div className="flex items-center justify-end space-x-3 pt-3 border-t border-gray-100">
        {onCancel && (
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={onCancel}
            disabled={isSubmitting}
          >
            Cancel
          </Button>
        )}
        <Button
          type="submit"
          variant="primary"
          size="sm"
          isLoading={isSubmitting}
          disabled={isSubmitting}
        >
          {isSubmitting ? 'Saving...' : 'Save Basic Details'}
        </Button>
      </div>
    </form>
  );
}
