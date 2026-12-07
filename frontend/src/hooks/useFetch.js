import { useState, useEffect } from 'react';
import api from '../services/api';

/**
 * Custom hook for declarative Fetch API queries with loading and error states.
 */
export function useFetch(endpoint, options = {}) {
  const [data, setData] = useState(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    let isMounted = true;
    setIsLoading(true);
    setError(null);

    api.get(endpoint, options)
      .then((res) => {
        if (isMounted) setData(res);
      })
      .catch((err) => {
        if (isMounted) setError(err.message || 'Fetch failed');
      })
      .finally(() => {
        if (isMounted) setIsLoading(false);
      });

    return () => {
      isMounted = false;
    };
  }, [endpoint]);

  return { data, isLoading, error };
}
