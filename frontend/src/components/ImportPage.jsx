import { useState } from 'react';
import { requestApi } from '../api.js';
import { display } from '../format.js';
import { useResource } from '../hooks.js';
import { ErrorMessage, Field } from './Common.jsx';

const statusLabels = { SUCCESS: 'Успешно', PARTIAL: 'Частично', FAILED: 'Ошибка' };

export default function ImportPage({ revision, refresh }) {
    const history = useResource('flats/imports', revision);
    const [file, setFile] = useState(null);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState(null);
    const [result, setResult] = useState(null);

    async function submit(event) {
        event.preventDefault();
        if (busy || !file) return;
        const form = event.currentTarget;
        const body = new FormData();
        body.append('file', file);
        setBusy(true);
        setError(null);
        setResult(null);
        try {
            const imported = await requestApi('flats/import', { method: 'POST', body });
            form.elements.namedItem('file').value = '';
            setFile(null);
            setResult(imported);
        } catch (exception) {
            setError(exception);
        } finally {
            setBusy(false);
            refresh();
        }
    }

    return <section>
        <header className="page-heading"><h1>Импорт квартир</h1></header>
        <form className="panel import-form" onSubmit={submit} aria-busy={busy}>
            <div className="import-file-controls">
                <Field label="XML-файл" name="file" type="file" accept=".xml,application/xml,text/xml" required
                    disabled={busy} onChange={event => {
                        setFile(event.currentTarget.files[0] ?? null);
                        setError(null);
                        setResult(null);
                    }} />
                <button className="primary" disabled={busy || !file}>{busy ? 'Импортируем…' : 'Импортировать'}</button>
            </div>
            <ErrorMessage error={error} />
            <p>Загрузите XML-файл с записями квартир. Ошибочные записи будут пропущены, остальные сохранятся.</p>
            {result && <div role="status">
                <p className="notice">Импорт завершён. Добавлено: {result.createdCount}. Пропущено: {result.failedCount}.</p>
                {result.errors.length > 0 && <details open>
                    <summary>Ошибки записей</summary>
                    <ul>{result.errors.map(item => <li key={item.recordNumber}>
                        Запись №{item.recordNumber}: {item.message}
                    </li>)}</ul>
                </details>}
            </div>}
        </form>
        <section className="panel import-history" aria-labelledby="import-history-heading">
            <header className="import-history-header">
                <h2 id="import-history-heading">История импорта</h2>
                <button type="button" onClick={refresh} disabled={history.loading}>Обновить</button>
            </header>
            {history.error && <div className="table-error"><ErrorMessage error={history.error} /></div>}
            <div className="table-scroll" aria-busy={history.loading}>
                <table aria-labelledby="import-history-heading">
                    <thead><tr>
                        <th scope="col">ID операции</th>
                        <th scope="col">Статус</th>
                        <th scope="col">Пользователь</th>
                        <th scope="col">Добавлено квартир</th>
                        <th scope="col">Пропущено</th>
                    </tr></thead>
                    <tbody>
                        {history.data?.length ? history.data.map(operation => <tr key={operation.id}>
                            <td>{display(operation.id, 'id')}</td>
                            <td><span className="import-status" data-status={operation.status}>{statusLabels[operation.status] ?? operation.status}</span></td>
                            <td>{operation.username}</td>
                            <td>{display(operation.createdCount)}</td>
                            <td>{display(operation.createdCount == null ? null : operation.failedCount)}</td>
                        </tr>) : <tr><td className="empty-state" colSpan={5}>
                            {history.loading ? 'Загрузка…' : history.error ? 'Не удалось загрузить историю.' : 'Импортов пока нет.'}
                        </td></tr>}
                    </tbody>
                </table>
            </div>
        </section>
    </section>;
}
