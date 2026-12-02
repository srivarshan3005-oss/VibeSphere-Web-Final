import { useEffect, useState, type ImgHTMLAttributes } from 'react';
import { api } from '../lib/api';

type Props = Omit<ImgHTMLAttributes<HTMLImageElement>, 'src' | 'onError'> & {
  /** Absolute URL of an upload on our API. */
  src: string;
  /** Called when the image could not be loaded (not allowed, deleted, offline). */
  onFail?: () => void;
};

/**
 * Image that needs authorisation (uploads attached to followers-only posts). A plain <img> cannot send the in-memory
 * bearer token, so the file is fetched through the API client and shown from a temporary object URL.
 */
export default function SecureImage({ src, onFail, alt, className, ...rest }: Props) {
  const [objectUrl, setObjectUrl] = useState<string | null>(null);

  useEffect(() => {
    let alive = true;
    let created: string | null = null;
    setObjectUrl(null);
    api
      .get<Blob>(src, { responseType: 'blob' })
      .then(res => {
        if (!alive) return;
        created = URL.createObjectURL(res.data);
        setObjectUrl(created);
      })
      .catch(() => {
        if (alive) onFail?.();
      });
    return () => {
      alive = false;
      if (created) URL.revokeObjectURL(created);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [src]);

  if (!objectUrl) return <div className={className} role="img" aria-label="Loading image" aria-busy="true" />;
  return <img {...rest} className={className} src={objectUrl} alt={alt} />;
}
