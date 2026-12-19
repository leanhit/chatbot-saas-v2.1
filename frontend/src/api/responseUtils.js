export const unwrapApiResponse = (response) => {
  const body = response?.data
  if (
    body &&
    typeof body === 'object' &&
    body.success === true &&
    Object.prototype.hasOwnProperty.call(body, 'data')
  ) {
    return { ...response, data: body.data }
  }
  return response
}

export const createUnwrappingApiClient = (client) => ({
  get: (...args) => client.get(...args).then(unwrapApiResponse),
  post: (...args) => client.post(...args).then(unwrapApiResponse),
  put: (...args) => client.put(...args).then(unwrapApiResponse),
  patch: (...args) => client.patch(...args).then(unwrapApiResponse),
  delete: (...args) => client.delete(...args).then(unwrapApiResponse)
})
