import { useContext } from 'react'
import { CompanyLogoContext } from '../company-logo-context.js'
import { Building2 } from 'lucide-react'
import { COMPANY_LOGOS } from '../app-config.js'

export default function CompanyLogo({ company, className = '', logoData }) {
  const companyLogos = useContext(CompanyLogoContext)
  logoData = logoData ?? companyLogos[company] ?? ''
  const logo = COMPANY_LOGOS[company]
  if (!logo && logoData.startsWith('data:image/png;base64,') && logoData.length<=240000) return <span className={['company-logo-frame',className].filter(Boolean).join(' ')}><img alt="Firmenlogo" src={logoData}/></span>
  if (!logo) return <Building2 size={18} />
  return (
    <span className={['company-logo-frame', className].filter(Boolean).join(' ')}>
      <img alt="" src={logo} />
    </span>
  )
}
