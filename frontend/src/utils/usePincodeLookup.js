import { useState, useRef, useCallback } from 'react';
import { apiRequest } from '../services/api';

export function usePincodeLookup() {
  const [lookingUp, setLookingUp] = useState(false);
  const [areas, setAreas] = useState([]);
  const [pinError, setPinError] = useState('');
  const [pinInfo, setPinInfo] = useState('');
  const [fallbackManual, setFallbackManual] = useState(false);
  const [lookupResult, setLookupResult] = useState(null);
  const lastFetchedPinRef = useRef('');

  const resetLookup = useCallback(() => {
    setLookingUp(false);
    setAreas([]);
    setPinError('');
    setPinInfo('');
    setFallbackManual(false);
    setLookupResult(null);
    lastFetchedPinRef.current = '';
  }, []);

  const lookupPincode = useCallback(async (rawPin, { force = false } = {}) => {
    const cleanPin = String(rawPin || '').replace(/\D/g, '').slice(0, 6);
    if (cleanPin.length !== 6) {
      setAreas([]);
      setPinError('');
      setPinInfo('');
      setFallbackManual(false);
      setLookupResult(null);
      lastFetchedPinRef.current = '';
      return null;
    }

    if (!force && lastFetchedPinRef.current === cleanPin && lookupResult) {
      return lookupResult;
    }

    lastFetchedPinRef.current = cleanPin;
    setLookingUp(true);
    setPinError('');
    setPinInfo('');
    setFallbackManual(false);

    const res = await apiRequest(`/api/pincode/${cleanPin}`);
    setLookingUp(false);

    if (res.ok && res.data?.status === 'SUCCESS') {
      const areaList = Array.isArray(res.data.areas) ? res.data.areas : [];
      const payload = {
        status: 'SUCCESS',
        pinCode: cleanPin,
        district: res.data.district || '',
        state: res.data.state || '',
        country: res.data.country || 'India',
        areas: areaList,
      };
      setAreas(areaList);
      setLookupResult(payload);
      setPinInfo(
        `${payload.district}${payload.state ? ', ' + payload.state : ''} verified`
      );
      return payload;
    }

    if (res.status === 400 || res.status === 404 || res.data?.status === 'INVALID') {
      const errMsg = res.data?.message || 'Invalid PIN code. Please check and try again.';
      setAreas([]);
      setLookupResult({ status: 'INVALID', pinCode: cleanPin, message: errMsg });
      setPinError(errMsg);
      return null;
    }

    // Backend unreachable or India Post API unavailable -> do NOT block manual entry / ordering
    setAreas([]);
    setFallbackManual(true);
    setPinError('');
    setPinInfo('PIN lookup unavailable right now. You can enter District/City and State manually.');
    setLookupResult({ status: 'UNAVAILABLE', pinCode: cleanPin, fallbackManual: true });
    return { status: 'UNAVAILABLE', fallbackManual: true, country: 'India' };
  }, [lookupResult]);

  return {
    lookingUp,
    areas,
    pinError,
    pinInfo,
    fallbackManual,
    lookupResult,
    lookupPincode,
    resetLookup,
  };
}
