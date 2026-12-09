import React, { useEffect, useState } from 'react';
import { apiRequest } from '../services/api';
import { useAuth } from '../context/AuthContext';
import AddressFormFields, { EMPTY_ADDRESS_FORM } from '../components/AddressFormFields';

export default function AddressesPage({ navigateTo }) {
  const { currentUser } = useAuth();
  const [addresses, setAddresses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showForm, setShowForm] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [formState, setFormState] = useState({ ...EMPTY_ADDRESS_FORM });
  const [saving, setSaving] = useState(false);
  const [toast, setToast] = useState(null);

  const notify = (msg, type = 'success') => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3500);
  };

  const loadAddresses = async () => {
    setLoading(true);
    const res = await apiRequest('/api/addresses');
    if (res.ok && Array.isArray(res.data)) {
      setAddresses(res.data);
    }
    setLoading(false);
  };

  useEffect(() => {
    if (!currentUser) {
      navigateTo('login');
      return;
    }
    loadAddresses();
  }, [currentUser, navigateTo]);

  const openAddForm = () => {
    setEditingId(null);
    setFormState({
      ...EMPTY_ADDRESS_FORM,
      fullName: currentUser?.username || '',
      isDefault: addresses.length === 0,
    });
    setShowForm(true);
  };

  const openEditForm = (addr) => {
    setEditingId(addr.id);
    setFormState({
      label: addr.label || 'Home',
      fullName: addr.fullName || '',
      phone: addr.phone || '',
      pinCode: addr.pinCode || '',
      area: addr.area || '',
      district: addr.district || '',
      state: addr.state || '',
      country: addr.country || 'India',
      fullAddress: addr.fullAddress || '',
      isDefault: !!addr.default || !!addr.isDefault,
    });
    setShowForm(true);
  };

  const handleSaveAddress = async (e) => {
    e.preventDefault();
    if (!/^\d{6}$/.test((formState.pinCode || '').trim())) {
      notify('PIN code must be exactly 6 numeric digits', 'error');
      return;
    }
    setSaving(true);
    const url = editingId ? `/api/addresses/${editingId}` : '/api/addresses';
    const method = editingId ? 'PUT' : 'POST';

    const res = await apiRequest(url, {
      method,
      body: JSON.stringify(formState),
    });
    setSaving(false);

    if (res.ok) {
      notify(editingId ? 'Address updated' : 'Address added successfully', 'success');
      setShowForm(false);
      setEditingId(null);
      await loadAddresses();
    } else {
      notify(res.error || 'Could not save address', 'error');
    }
  };

  const handleDelete = async (id) => {
    const res = await apiRequest(`/api/addresses/${id}`, { method: 'DELETE' });
    if (res.ok) {
      notify('Address removed', 'info');
      await loadAddresses();
    } else {
      notify(res.error || 'Failed to delete address', 'error');
    }
  };

  const handleSetDefault = async (id) => {
    const res = await apiRequest(`/api/addresses/${id}/default`, { method: 'PUT' });
    if (res.ok) {
      notify('Default address updated', 'success');
      await loadAddresses();
    }
  };

  if (loading) {
    return <div style={{ textAlign: 'center', padding: '4rem' }}>Loading your saved addresses...</div>;
  }

  return (
    <div style={{ maxWidth: '920px', margin: '0 auto', padding: '1rem 0 3rem' }}>
      {toast && (
        <div className="toast-container">
          <div className={`toast toast-${toast.type}`}>{toast.msg}</div>
        </div>
      )}

      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem', margin: '1.5rem 0' }}>
        <div>
          <h2 style={{ fontFamily: 'Playfair Display, serif', fontSize: '2rem', margin: 0 }}>
            Saved Delivery Addresses
          </h2>
          <p style={{ color: '#6b7280', fontSize: '0.9rem', marginTop: '0.25rem' }}>
            Enter your 6-digit PIN code to auto-fill Area, District, State & Country.
          </p>
        </div>
        {!showForm && (
          <button type="button" className="btn btn-accent" onClick={openAddForm}>
            + Add Address
          </button>
        )}
      </div>

      {showForm && (
        <form onSubmit={handleSaveAddress} className="saved-address-form-card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem' }}>
            <h3 style={{ margin: 0 }}>{editingId ? 'Edit Address' : 'Add New Address'}</h3>
            <button
              type="button"
              className="btn btn-outline"
              style={{ padding: '0.35rem 0.8rem', fontSize: '0.82rem' }}
              onClick={() => {
                setShowForm(false);
                setEditingId(null);
              }}
            >
              Cancel
            </button>
          </div>

          <AddressFormFields value={formState} onChange={setFormState} showLabelAndDefault={true} />

          <div style={{ display: 'flex', gap: '0.75rem', marginTop: '1.1rem' }}>
            <button type="submit" className="btn btn-primary" disabled={saving}>
              {saving ? 'Saving...' : editingId ? 'Update Address' : 'Save Address'}
            </button>
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => {
                setShowForm(false);
                setEditingId(null);
              }}
            >
              Cancel
            </button>
          </div>
        </form>
      )}

      {addresses.length === 0 && !showForm ? (
        <div className="empty-state">
          <div className="empty-icon">📍</div>
          <h3>No saved addresses yet</h3>
          <p>Add a delivery address once for faster 1-click checkout.</p>
          <button type="button" className="btn btn-accent" onClick={openAddForm}>
            + Add Your First Address
          </button>
        </div>
      ) : (
        <div className="saved-addresses-grid">
          {addresses.map((addr) => {
            const isDef = !!addr.default || !!addr.isDefault;
            return (
              <div key={addr.id} className={`saved-address-card ${isDef ? 'default' : ''}`}>
                <div className="saved-address-top">
                  <span className="address-label-badge">{addr.label || 'Home'}</span>
                  {isDef && <span className="address-default-badge">✓ Default</span>}
                </div>
                <div className="saved-address-name">
                  {addr.fullName} {addr.phone ? `• ${addr.phone}` : ''}
                </div>
                <div className="saved-address-lines">
                  <div>{addr.fullAddress}</div>
                  <div>
                    {addr.area ? `${addr.area}, ` : ''}
                    {addr.district}, {addr.state} - <b>{addr.pinCode}</b>
                  </div>
                  <div style={{ color: '#6b7280', fontSize: '0.8rem' }}>{addr.country || 'India'}</div>
                </div>
                <div className="saved-address-actions">
                  {!isDef && (
                    <button
                      type="button"
                      className="btn btn-outline"
                      style={{ padding: '0.32rem 0.7rem', fontSize: '0.78rem' }}
                      onClick={() => handleSetDefault(addr.id)}
                    >
                      Set Default
                    </button>
                  )}
                  <button
                    type="button"
                    className="btn btn-outline"
                    style={{ padding: '0.32rem 0.7rem', fontSize: '0.78rem' }}
                    onClick={() => openEditForm(addr)}
                  >
                    Edit
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline"
                    style={{ padding: '0.32rem 0.7rem', fontSize: '0.78rem', color: '#dc2626', borderColor: '#fca5a5' }}
                    onClick={() => handleDelete(addr.id)}
                  >
                    Delete
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
