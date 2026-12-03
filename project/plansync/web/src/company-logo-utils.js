export async function prepareCompanyLogo(file) {
  if (!file || file.size > 10 * 1024 * 1024 || !['image/png','image/jpeg','image/webp'].includes(file.type)) throw new Error('Bitte PNG, JPG oder WebP bis 10 MB auswählen.')
  const bitmap = await createImageBitmap(file)
  try {
    const scale = Math.min(1,256 / Math.max(bitmap.width,bitmap.height))
    const canvas=document.createElement('canvas')
    canvas.width=Math.max(1,Math.round(bitmap.width*scale)); canvas.height=Math.max(1,Math.round(bitmap.height*scale))
    canvas.getContext('2d').drawImage(bitmap,0,0,canvas.width,canvas.height)
    const result=canvas.toDataURL('image/png')
    if(result.length>240000) throw new Error('Das Logo ist zu detailreich. Bitte ein einfacheres Bild verwenden.')
    return result
  } finally { bitmap.close() }
}
