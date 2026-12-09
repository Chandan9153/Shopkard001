import React, { useState, useEffect } from 'react';
import { usePincodeLookup } from '../utils/usePincodeLookup';

export const EMPTY_ADDRESS_FORM = {
  label: 'Home',
  fullName: '',
  phone: '',
  pinCode: '',
  area: '',
  district: '',
  state: '',
  country: 'India',
  fullAddress: '',
  isDefault: false,
};

export default function AddressFormFields({
  value,
  onChange,
  showLabelAndDefault = true,
  compact = false,
}) {
  const {
    lookingUp,
    areas,
    pinError,
    pinInfo,
    fallbackManual,
    lookupPincode,
    resetLookup,
  } = usePincodeLookup();

  const [manualAreaMode, setManualAreaMode] = useState(false);

  useEffect(() => {
    const pin = String(value.pinCode || '').replace(/\D/g, '');
    if (pin.length === 6 && areas.length === 0 && !lookingUp && !pinError && !fallbackManual) {
      lookupPincode(pin).then((res) => {
        if (res?.status === 'SUCCESS') {
          onChange((prev) => ({
            ...prev,
            district: prev.district || res.district || '',
            state: prev.state || res.state || '',
            country: prev.country || res.country || 'India',
            area: prev.area || (res.areas && res.areas[0]) || '',
          }));
        }
      });
    } else if (pin.length < 6) {
      resetLookup();
    }
  }, [value.pinCode]);

  const handlePinChange = async (rawInput) => {
    const cleanPin = rawInput.replace(/\D/g, '').slice(0, 6);
    setManualAreaMode(false);
    onChange((prev) => ({
      ...prev,
      pinCode: cleanPin,
    }));

    if (cleanPin.length === 6) {
      const result = await lookupPincode(cleanPin, { force: true });
      if (result?.status === 'SUCCESS') {
        const areaList = result.areas || [];
        onChange((prev) => ({
          ...prev,
          pinCode: cleanPin,
          district: result.district || prev.district,
          state: result.state || prev.state,
          country: result.country || 'India',
          area: areaList.length > 0 ? areaList[0] : '',
        }));
      } else if (result?.status === 'UNAVAILABLE') {
        onChange((prev) => ({
          ...prev,
          pinCode: cleanPin,
          country: prev.country || 'India',
        }));
      }
    }
  };

  const updateField = (field, fieldValue) => {
    onChange((prev) => ({ ...prev, [field]: fieldValue }));
  };

  const hasDropdownAreas = areas.length > 1 && !manualAreaMode;

  return (
    <div className={`address-fields-grid ${compact ? 'compact' : ''}`}>
      {/* Rule 1: PIN Code MUST be the first field */}
      <div className="form-group">
        <label className="form-label">PIN Code * (6 digits)</label>
        <input
          type="text"
          inputMode="numeric"
          pattern="\d{6}"
          maxLength={6}
          className="form-control"
          placeholder="e.g. 560001 or 110001"
          value={value.pinCode}
          onChange={(e) => handlePinChange(e.target.value)}
          required
        />
        {lookingUp && (
          <div className="pin-status-text loading">Finding your area...</div>
        )}
        {!lookingUp && pinError && (
          <div className="pin-status-text error">{pinError}</div>
        )}
        {!lookingUp && !pinError && pinInfo && (
          <div className={`pin-status-text ${fallbackManual ? 'manual' : 'success'}`}>
            {fallbackManual ? `⚠️ ${pinInfo}` : `✓ ${pinInfo}`}
          </div>
        )}
      </div>

      {/* Area / Post Office (Dropdown when multiple areas match the PIN code) */}
      <div className="form-group">
        <label className="form-label">Area / Post Office</label>
        {hasDropdownAreas ? (
          <div>
            <select
              className="form-control"
              value={areas.includes(value.area) ? value.area : areas[0]}
              onChange={(e) => {
                if (e.target.value === '__OTHER__') {
                  setManualAreaMode(true);
                  updateField('area', '');
                } else {
                  updateField('area', e.target.value);
                }
              }}
            >
              {areas.map((a) => (
                <option key={a} value={a}>
                  {a}
                </option>
              ))}
              <option value="__OTHER__">Other area (type manually)</option>
            </select>
          </div>
        ) : (
          <div style={{ display: 'flex', gap: '0.4rem' }}>
            <input
              type="text"
              className="form-control"
              placeholder="Area, Locality or Post Office"
              value={value.area}
              onChange={(e) => updateField('area', e.target.value)}
            />
            {areas.length > 1 && manualAreaMode && (
              <button
                type="button"
                className="btn btn-outline"
                style={{ padding: '0.35rem 0.65rem', fontSize: '0.78rem', whiteSpace: 'nowrap' }}
                onClick={() => {
                  setManualAreaMode(false);
                  updateField('area', areas[0] || '');
                }}
              >
                List
              </button>
            )}
          </div>
        )}
      </div>

      {/* Editable District/City & State (auto-filled but always editable) */}
      <div className="address-two-col">
        <div className="form-group">
          <label className="form-label">District / City *</label>
          <input
            type="text"
            className="form-control"
            placeholder="District / City"
            value={value.district}
            onChange={(e) => updateField('district', e.target.value)}
            required
          />
        </div>
        <div className="form-group">
          <label className="form-label">State *</label>
          <input
            type="text"
            className="form-control"
            placeholder="State"
            value={value.state}
            onChange={(e) => updateField('state', e.target.value)}
            required
          />
        </div>
      </div>

      <div className="address-two-col">
        <div className="form-group">
          <label className="form-label">Country</label>
          <input
            type="text"
            className="form-control"
            value={value.country || 'India'}
            onChange={(e) => updateField('country', e.target.value)}
          />
        </div>
        {showLabelAndDefault && (
          <div className="form-group">
            <label className="form-label">Address Label</label>
            <select
              className="form-control"
              value={value.label || 'Home'}
              onChange={(e) => updateField('label', e.target.value)}
            >
              <option value="Home">Home</option>
              <option value="Work">Work</option>
              <option value="Other">Other</option>
            </select>
          </div>
        )}
      </div>

      <div className="address-two-col">
        <div className="form-group">
          <label className="form-label">Recipient Name *</label>
          <input
            type="text"
            className="form-control"
            placeholder="Full Name"
            value={value.fullName}
            onChange={(e) => updateField('fullName', e.target.value)}
            required
          />
        </div>
        <div className="form-group">
          <label className="form-label">Mobile Number * (10 digits)</label>
          <input
            type="tel"
            inputMode="numeric"
            pattern="\d{10}"
            maxLength={10}
            className="form-control"
            placeholder="10-digit mobile number"
            value={value.phone}
            onChange={(e) => updateField('phone', e.target.value.replace(/\D/g, '').slice(0, 10))}
            required
          />
          {value.phone && value.phone.replace(/\D/g, '').length > 0 && value.phone.replace(/\D/g, '').length < 10 && (
            <div className="pin-status-text error">Enter a valid 10-digit mobile number</div>
          )}
        </div>
      </div>

      <div className="form-group">
        <label className="form-label">Full Address (House No., Building, Street, Landmark) *</label>
        <textarea
          rows={2}
          className="form-control"
          placeholder="Flat / House No., Building, Street Name, Landmark"
          value={value.fullAddress}
          onChange={(e) => updateField('fullAddress', e.target.value)}
          required
        />
      </div>

      {showLabelAndDefault && (
        <label className="address-checkbox-row">
          <input
            type="checkbox"
            checked={!!value.isDefault}
            onChange={(e) => updateField('isDefault', e.target.checked)}
          />
          <span>Set as default delivery address</span>
        </label>
      )}
    </div>
  );
}
