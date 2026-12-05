import { useState, useEffect } from 'react'
import { apiFetch } from '../api'
import { useT } from '../LanguageContext'
import IconPickerPanel from './IconPickerPanel'
import AutocompleteInput from './AutocompleteInput'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'

export default function CreateForm({ onCreated, printEnabled = true }) {
  const { t } = useT()
  const [name, setName] = useState('')
  const [names, setNames] = useState([])

  useEffect(() => {
    apiFetch('/products/names').then(setNames).catch(() => {})
  }, [])

  const [icon, setIcon] = useState('')
  const [qty, setQty] = useState('1')
  const [units, setUnits] = useState('')
  const [calories, setCalories] = useState('')
  const [protein, setProtein] = useState('')
  const [busy, setBusy] = useState(false)
  const [warn, setWarn] = useState(false)
  const [error, setError] = useState(null)
  const [saved, setSaved] = useState(false)
  const quantity = Number(qty)

  async function handleSubmit(e) {
    e.preventDefault()
    if (!quantity) return
    setBusy(true); setWarn(false); setError(null); setSaved(false)
    const item = {
      name, icon_filename: icon, units: units === '' ? null : Number(units),
      calories: calories === '' ? null : Number(calories),
      protein: protein === '' ? null : Number(protein),
    }
    try {
      if (quantity > 1) {
        const items = Array.from({ length: quantity }, () => item)
        const products = await apiFetch(`/products/bulk?print_labels=${printEnabled}`, {
          method: 'POST', body: JSON.stringify({ items }),
        })
        if (products.some(product => product.print_warning)) setWarn(true)
      } else {
        const product = await apiFetch('/products', {
          method: 'POST',
          body: JSON.stringify(item),
        })
        if (product.print_warning) setWarn(true)
      }
      setSaved(true)
      setName('')
      setQty('1')
      setUnits('')
      setCalories('')
      setProtein('')
      onCreated()
    } catch (err) {
      setError(err.message || t('failedToSave'))
    } finally {
      setBusy(false)
    }
  }

  const btnLabel = busy ? t('saving')
    : quantity > 1 ? t('addN', { n: quantity })
    : printEnabled ? t('addAndPrint') : t('add')

  return (
    <Card className="mb-6 max-w-xl">
      <CardHeader>
        <CardTitle>{t('addProduct')}</CardTitle>
      </CardHeader>
      <CardContent>
        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          <AutocompleteInput
            value={name} onChange={setName}
            placeholder={t('productName')} required
            names={names}
          />
          <IconPickerPanel value={icon} onChange={setIcon} productName={name} />

          <div className="flex items-center gap-2">
            <Label className="whitespace-nowrap">{t('unitsPerProduct')}</Label>
            <Input
              type="number" min={1} value={units}
              onChange={e => setUnits(e.target.value)}
              className="w-20 text-center"
              placeholder={t('unitsPlaceholder')}
            />
          </div>

          <div className="grid grid-cols-2 gap-2">
            {[
              ['calories', calories, setCalories],
              ['protein', protein, setProtein],
            ].map(([field, value, setValue]) => (
              <div key={field} className="space-y-1">
                <Label htmlFor={field}>{t(field)}</Label>
                <Input
                  id={field} inputMode="numeric" pattern="[0-9]*" maxLength={10} value={value}
                  onChange={e => {
                    const next = e.target.value
                    if (/^[0-9]*$/.test(next) && Number(next) <= 2147483647) setValue(next)
                  }}
                />
              </div>
            ))}
          </div>

          {warn && printEnabled && <p className="text-amber-600 text-sm">{t('savedPrintFailed')}</p>}
          {saved && <p className="text-sm text-muted-foreground">{t('saved')}</p>}
          {error && <p className="text-destructive text-sm">{error}</p>}

          <div className="flex flex-wrap items-center justify-end gap-2">
            <Button type="submit" disabled={busy || !quantity}>{btnLabel}</Button>
            <div className="flex items-center gap-1" role="group" aria-label={t('qty')}>
              <Button type="button" variant="outline" size="icon" aria-label={t('decreaseQty')}
                disabled={quantity <= 1} onClick={() => setQty(String(quantity - 1))}>−</Button>
              <Input
                inputMode="numeric" value={qty} required
                onChange={e => {
                  const next = e.target.value
                  if (/^[0-9]*$/.test(next)) setQty(next === '' ? '' : String(Math.min(99, Number(next))))
                }}
                className="w-12 px-1 text-center"
                aria-label={t('qty')}
              />
              <Button type="button" variant="outline" size="icon" aria-label={t('increaseQty')}
                disabled={quantity >= 99} onClick={() => setQty(String(quantity + 1))}>+</Button>
            </div>
          </div>
        </form>
      </CardContent>
    </Card>
  )
}
