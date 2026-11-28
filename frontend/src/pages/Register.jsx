import { useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api, errorText } from '../api';
import { Alert, Button, Field } from '../components/ui';
import AuthFrame from './AuthFrame';

const EMPTY = {
  username: '',
  fullName: '',
  phone: '',
  email: '',
  dateOfBirth: '',
  gender: '',
  heightCm: '',
  weightKg: '',
  password: '',
  confirmPassword: '',
};

function ageOn(dateValue) {
  if (!dateValue) return null;
  const dob = new Date(`${dateValue}T00:00:00`);
  if (Number.isNaN(dob.getTime())) return null;
  const today = new Date();
  let age = today.getFullYear() - dob.getFullYear();
  const month = today.getMonth() - dob.getMonth();
  if (month < 0 || (month === 0 && today.getDate() < dob.getDate())) age -= 1;
  return age;
}

function bmiPreview(heightCm, weightKg) {
  const height = Number(heightCm);
  const weight = Number(weightKg);
  if (!Number.isFinite(height) || !Number.isFinite(weight)) return null;
  if (height < 50 || height > 250 || weight < 2 || weight > 300) return null;
  const metres = height / 100;
  return Math.round((weight / (metres * metres)) * 10) / 10;
}

function bmiCategory(bmi) {
  if (bmi < 18.5) return 'Underweight';
  if (bmi < 25) return 'Normal';
  if (bmi < 30) return 'Overweight';
  return 'Obese';
}

export default function Register() {
  const navigate = useNavigate();
  const [form, setForm] = useState(EMPTY);
  const [errors, setErrors] = useState({});
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [pending, setPending] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);

  const bmi = useMemo(() => bmiPreview(form.heightCm, form.weightKg), [form.heightCm, form.weightKg]);
  const under18 = ageOn(form.dateOfBirth) !== null && ageOn(form.dateOfBirth) < 18;

  function set(key, value) {
    setForm((current) => ({ ...current, [key]: value }));
    setErrors((current) => ({ ...current, [key]: '' }));
  }

  function validate() {
    const next = {};
    if (!/^[A-Za-z0-9_]{3,20}$/.test(form.username.trim())) {
      next.username = 'Use 3–20 letters, numbers, or underscores.';
    }
    if (!form.fullName.trim()) next.fullName = 'Full name is required.';
    if (!/^[0-9]{10}$/.test(form.phone.trim())) next.phone = 'Enter a 10-digit phone number.';
    if (form.email.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
      next.email = 'Enter a valid email or leave it blank.';
    }
    if (!form.dateOfBirth) next.dateOfBirth = 'Date of birth is required.';
    else if (form.dateOfBirth > new Date().toISOString().slice(0, 10)) {
      next.dateOfBirth = 'Date of birth cannot be in the future.';
    }
    const height = Number(form.heightCm);
    const weight = Number(form.weightKg);
    if (!form.heightCm || height < 50 || height > 250) next.heightCm = 'Height must be between 50 and 250 cm.';
    if (!form.weightKg || weight < 2 || weight > 300) next.weightKg = 'Weight must be between 2 and 300 kg.';
    if (form.password.length < 8) next.password = 'Password must be at least 8 characters.';
    if (form.confirmPassword !== form.password) next.confirmPassword = 'Passwords do not match.';
    return next;
  }

  async function onSubmit(event) {
    event.preventDefault();
    setError('');
    setSuccess('');
    const next = validate();
    setErrors(next);
    if (Object.keys(next).length) return;
    setPending(true);
    try {
      await api('/api/auth/register', {
        method: 'POST',
        auth: false,
        body: {
          username: form.username.trim(),
          fullName: form.fullName.trim(),
          phone: form.phone.trim(),
          email: form.email.trim() || null,
          dateOfBirth: form.dateOfBirth,
          gender: form.gender || null,
          heightCm: Number(form.heightCm),
          weightKg: Number(form.weightKg),
          password: form.password,
        },
      });
      setSuccess('Account created. Redirecting to sign in…');
      setTimeout(() => {
        navigate('/login', {
          replace: true,
          state: { notice: 'Account created. Sign in with your username, phone, or email.' },
        });
      }, 900);
    } catch (err) {
      setError(errorText(err));
    } finally {
      setPending(false);
    }
  }

  return (
    <AuthFrame
      wide
      title="Create your account"
      text="Registration opens a member profile. BMI is calculated from height and weight and checked again on the server."
    >
      <form onSubmit={onSubmit} className="stack" noValidate>
        <Alert tone="good">{success}</Alert>
        <Alert>{error}</Alert>
        <Field label="Username" error={errors.username} hint="3–20 characters. Letters, numbers, underscores.">
          <input value={form.username} onChange={(e) => set('username', e.target.value)} autoComplete="username" required />
        </Field>
        <Field label="Full name" error={errors.fullName}>
          <input value={form.fullName} onChange={(e) => set('fullName', e.target.value)} autoComplete="name" required />
        </Field>
        <div className="split">
          <Field label="Phone number" error={errors.phone}>
            <input inputMode="numeric" maxLength={10} value={form.phone} onChange={(e) => set('phone', e.target.value.replace(/\D/g, '').slice(0, 10))} required />
          </Field>
          <Field label="Email" error={errors.email} hint="Optional.">
            <input type="email" value={form.email} onChange={(e) => set('email', e.target.value)} autoComplete="email" />
          </Field>
        </div>
        <div className="split">
          <Field label="Date of birth" error={errors.dateOfBirth}>
            <input type="date" value={form.dateOfBirth} max={new Date().toISOString().slice(0, 10)} onChange={(e) => set('dateOfBirth', e.target.value)} required />
          </Field>
          <Field label="Gender" hint="Optional.">
            <select value={form.gender} onChange={(e) => set('gender', e.target.value)}>
              <option value="">Prefer not to say</option>
              <option value="FEMALE">Female</option>
              <option value="MALE">Male</option>
              <option value="OTHER">Other</option>
              <option value="PREFER_NOT_TO_SAY">Prefer not to say</option>
            </select>
          </Field>
        </div>
        <div className="split">
          <Field label="Height (cm)" error={errors.heightCm}>
            <input type="number" min="50" max="250" step="0.1" value={form.heightCm} onChange={(e) => set('heightCm', e.target.value)} required />
          </Field>
          <Field label="Weight (kg)" error={errors.weightKg}>
            <input type="number" min="2" max="300" step="0.1" value={form.weightKg} onChange={(e) => set('weightKg', e.target.value)} required />
          </Field>
        </div>
        <div className="bmi-box" aria-live="polite">
          <span>BMI</span>
          <strong>{bmi == null ? '—' : bmi.toFixed(1)}</strong>
          {bmi != null && !under18 ? <em>{bmiCategory(bmi)} · adult WHO scale</em> : null}
          {bmi != null && under18 ? <em>Category hidden under 18. Adult WHO scale is not applied.</em> : null}
        </div>
        <Field label="Password" error={errors.password} hint="At least 8 characters.">
          <span className="pw-wrap">
            <input type={showPassword ? 'text' : 'password'} value={form.password} onChange={(e) => set('password', e.target.value)} autoComplete="new-password" required minLength={8} />
            <button type="button" className="pw-toggle" onClick={() => setShowPassword((v) => !v)}>
              {showPassword ? 'Hide' : 'Show'}
            </button>
          </span>
        </Field>
        <Field label="Confirm password" error={errors.confirmPassword}>
          <span className="pw-wrap">
            <input type={showConfirm ? 'text' : 'password'} value={form.confirmPassword} onChange={(e) => set('confirmPassword', e.target.value)} autoComplete="new-password" required />
            <button type="button" className="pw-toggle" onClick={() => setShowConfirm((v) => !v)}>
              {showConfirm ? 'Hide' : 'Show'}
            </button>
          </span>
        </Field>
        <Button type="submit" disabled={pending || Boolean(success)}>
          {pending ? 'Creating account…' : 'Create account'}
        </Button>
      </form>
      <p className="auth-switch">
        Already registered? <Link to="/login">Sign in</Link>
      </p>
    </AuthFrame>
  );
}
