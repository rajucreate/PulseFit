import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { errorText } from '../api';
import { useAuth } from '../auth';
import { Alert, Button, Field } from '../components/ui';
import AuthFrame from './AuthFrame';

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const notice = location.state?.notice || '';
  const [pending, setPending] = useState(false);

  async function onSubmit(event) {
    event.preventDefault();
    setError('');
    setPending(true);
    try {
      const signedIn = await login(email.trim(), password);
      navigate(signedIn?.mustChangePassword ? '/password-change' : (location.state?.from || '/'), { replace: true });
    } catch (err) {
      setError(errorText(err));
    } finally {
      setPending(false);
    }
  }

  return (
    <AuthFrame
      title="Sign in"
      text="Sign in with your username, phone number, or email."
    >
      <form onSubmit={onSubmit} className="stack">
        <Alert tone="good">{notice}</Alert>
        <Alert>{error}</Alert>
        <Field label="Username, phone, or email">
          <input autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </Field>
        <Field label="Password">
          <input type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} required />
        </Field>
        <Button type="submit" disabled={pending}>
          {pending ? 'Signing in…' : 'Sign in'}
        </Button>
      </form>
      <p className="auth-switch">
        <Link to="/forgot">Forgot password?</Link>
      </p>
      <p className="auth-switch">
        New here? <Link to="/register">Create an account</Link>
      </p>
      <aside className="demo-card">
        <p>Local admin</p>
        <code>admin@pulsefit.com</code>
        <code>Admin@PulseFit2026</code>
      </aside>
      <aside className="demo-card">
        <p>Trainee</p>
        <code>trainee@pulsefit.com</code>
        <code>Trainee@PulseFit2026</code>
      </aside>
    </AuthFrame>
  );
}
