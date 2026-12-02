import { useState, type FormEvent } from 'react';
import Button from '../Button';

type Option = { value: string; label: string };

/** One-line "add" form: a labelled text input, an optional select and a submit button. Validates that text is non-empty. */
export default function QuickAdd({ label, maxLength = 160, options, optionLabel, onAdd }: {
  label: string;
  maxLength?: number;
  options?: Option[];
  optionLabel?: string;
  onAdd: (text: string, option: string) => Promise<void>;
}) {
  const [text, setText] = useState('');
  const [option, setOption] = useState(options?.[0]?.value ?? '');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (!text.trim()) {
      setError(`Enter text for "${label}".`);
      return;
    }
    setError('');
    setBusy(true);
    try {
      await onAdd(text.trim(), option);
      setText('');
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="life-quickadd" onSubmit={submit} noValidate aria-label={label}>
      <label className="visually-hidden" htmlFor={`qa-${label}`}>{label}</label>
      <input id={`qa-${label}`} className="input" value={text} maxLength={maxLength} placeholder={label} onChange={e => setText(e.target.value)} aria-invalid={error ? true : undefined} />
      {options ? (
        <select className="input" aria-label={optionLabel ?? 'Type'} value={option} onChange={e => setOption(e.target.value)}>
          {options.map(o => <option key={o.value} value={o.value}>{o.label}</option>)}
        </select>
      ) : null}
      <Button type="submit" icon="plus" loading={busy}>Add</Button>
      {error ? <p className="field-error" role="alert">{error}</p> : null}
    </form>
  );
}
