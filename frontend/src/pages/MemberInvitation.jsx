import { useEffect, useMemo, useState } from 'react';
import { api, errorText } from '../api';
import { Alert, Button, Empty, Field, PageHeader, Spinner } from '../components/ui';

const EMPTY = { username: '', fullName: '', email: '', phone: '', heightCm: '', weightKg: '' };

function bmiPreview(heightCm, weightKg) {
  const height = Number(heightCm);
  const weight = Number(weightKg);
  if (!Number.isFinite(height) || !Number.isFinite(weight)) return '';
  if (height < 50 || height > 250 || weight < 2 || weight > 300) return '';
  const metres = height / 100;
  return (Math.round((weight / (metres * metres)) * 10) / 10).toFixed(1);
}

export default function MemberInvitation() {
  const [form, setForm] = useState(EMPTY);
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const bmi = useMemo(() => bmiPreview(form.heightCm, form.weightKg), [form.heightCm, form.weightKg]);

  function set(field, value) {
    setForm((current) => ({ ...current, [field]: value }));
  }

  async function load() {
    setLoading(true);
    try {
      setRows(await api('/api/auth/member-invitations'));
    } catch (err) {
      setError(errorText(err));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, []);

  async function create(event) {
    event.preventDefault();
    setPending(true);
    setError('');
    setNotice('');
    try {
      const created = await api('/api/auth/member-invitations', {
        method: 'POST',
        body: {
          username: form.username.trim(),
          fullName: form.fullName.trim(),
          email: form.email.trim(),
          phone: form.phone.trim(),
          heightCm: Number(form.heightCm),
          weightKg: Number(form.weightKg),
        },
      });
      setNotice(created.message);
      setForm(EMPTY);
      await load();
    } catch (err) {
      setError(errorText(err));
    } finally {
      setPending(false);
    }
  }

  async function resend(row) {
    setError('');
    setNotice('');
    try {
      const updated = await api(`/api/auth/member-invitations/${row.userId}/resend`, { method: 'POST' });
      setNotice(updated.message);
      await load();
    } catch (err) {
      setError(errorText(err));
    }
  }

  return (
    <div>
      <PageHeader
        eyebrow="Admin"
        title="Member invitation"
        text="Create the member account here. The server chooses the first password and emails it. The member must change that password at first login."
      />
      <Alert>{error}</Alert>
      {notice ? <Alert tone="info">{notice}</Alert> : null}
      <section className="panel">
        <h2>New member</h2>
        <form className="form-grid" onSubmit={create}>
          <Field label="Username">
            <input value={form.username} onChange={(e) => set('username', e.target.value)} minLength={4} required />
          </Field>
          <Field label="Full name">
            <input value={form.fullName} onChange={(e) => set('fullName', e.target.value)} required />
          </Field>
          <Field label="Email">
            <input type="email" value={form.email} onChange={(e) => set('email', e.target.value)} required />
          </Field>
          <Field label="Phone number">
            <input value={form.phone} onChange={(e) => set('phone', e.target.value)} inputMode="numeric" pattern="[0-9]{10}" required />
          </Field>
          <Field label="Height (cm)">
            <input type="number" min="50" max="250" step="0.1" value={form.heightCm} onChange={(e) => set('heightCm', e.target.value)} required />
          </Field>
          <Field label="Weight (kg)">
            <input type="number" min="2" max="300" step="0.1" value={form.weightKg} onChange={(e) => set('weightKg', e.target.value)} required />
          </Field>
          <Field label="BMI">
            <input value={bmi} readOnly placeholder="Calculated from height and weight" />
          </Field>
          <Button type="submit" disabled={pending}>{pending ? 'Saving…' : 'Create member'}</Button>
        </form>
      </section>
      {loading ? <Spinner label="Loading invitations" /> : null}
      {!loading && rows.length === 0 ? <Empty title="No pending invitations" text="Members appear here until they change the first password." /> : null}
      {!loading && rows.length > 0 ? (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Username</th><th>Name</th><th>Email</th><th>Phone</th><th /></tr>
            </thead>
            <tbody>
              {rows.map((row) => (
                <tr key={row.userId}>
                  <td>{row.username}</td>
                  <td>{row.fullName}</td>
                  <td>{row.email}</td>
                  <td>{row.phone}</td>
                  <td className="actions"><Button variant="secondary" onClick={() => resend(row)}>Resend invite</Button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}
    </div>
  );
}
