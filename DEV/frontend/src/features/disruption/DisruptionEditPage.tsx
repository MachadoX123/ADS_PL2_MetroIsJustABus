import { Link, Navigate, useParams } from 'react-router-dom';
import { Alert, AlertDescription } from '../../components/ui/alert';
import { DisruptionForm } from './DisruptionForm';
import { useDisruption } from './useDisruptionsApi';

export function DisruptionEditPage() {
  const { id = '' } = useParams<{ id: string }>();
  const { data: disruption, isPending, error } = useDisruption(id);

  if (disruption?.status === 'RESOLVED') {
    return <Navigate to={`/staff/disruptions/${id}`} replace />;
  }
  if (disruption) {
    return <DisruptionForm key={disruption.id} disruption={disruption} />;
  }
  return (
    <div className="mx-auto max-w-2xl space-y-4 px-4 py-8">
      {isPending && <p role="status">Loading disruption…</p>}
      {error && <Alert variant="destructive"><AlertDescription>{error.message}</AlertDescription></Alert>}
      <Link to="/staff/disruptions" className="text-sm font-medium text-blue-700 hover:underline">Back to list</Link>
    </div>
  );
}
