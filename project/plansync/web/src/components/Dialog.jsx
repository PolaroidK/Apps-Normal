import useAccessibleDialog from '../hooks/useAccessibleDialog.js'

/** Modaler Dialog mit Fokusfalle, Escape zum Schließen und Beschriftung. */
export default function Dialog({ as: Element = 'div', children, className = '', labelledBy, onClose, ...props }) {
  const dialogRef = useAccessibleDialog(onClose)
  return (
    <div className="modal-backdrop" role="presentation">
      <Element aria-labelledby={labelledBy} aria-modal="true" className={`dialog ${className}`} ref={dialogRef} role="dialog" tabIndex="-1" {...props}>
        {children}
      </Element>
    </div>
  )
}
