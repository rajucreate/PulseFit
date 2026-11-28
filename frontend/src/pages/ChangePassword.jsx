import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, errorText } from '../api';
import { useAuth } from '../auth';
import { Alert, Button, Field } from '../components/ui';
import AuthFrame from './AuthFrame';

export default function ChangePassword() {
  const { logout } = useAuth();
  const navigate = useNavigate();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [pending, setPending] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setPending(true);
    setError('');
    try {
      const result = await api('/api/auth/password-change', {
        method: 'POST',
        body: { currentPassword, newPassword, confirmPassword },
      });
      await logout();
      navigate('/login', { replace: true, state: { notice: result.message } });
    } catch (err) {
      setError(errorText(err));
    } finally {
      setPending(false);
    }
  }

  return (
    <AuthFrame
      title="Reset password"
      text="This is your first sign-in. Choose a new password before using the club. It must be at least 8 characters, include letters and numbers, and be different from the password in your email."
    >
      <form onSubmit={submit} className="stack">
        <Alert>{error}</Alert>
        <Field label="Current password">
          <input type="password" value={currentPassword} onChange={(e) => setCurrentPassword(e.target.value)} required />
        </Field>
        <Field label="New password">
          <input type="password" value={newPassword} onChange={(e) => setNewPassword(e.target.value)} minLength={8} required />
        </Field>
        <Field label="Confirm password">
          <input type="password" value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} minLength={8} required />
        </Field>
        <Button type="submit" disabled={pending}>{pending ? 'Saving…' : 'Save password'}</Button>
      </form>
    </AuthFrame>
  );
}
