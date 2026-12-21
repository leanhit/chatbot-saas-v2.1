import axios from '@/plugins/axios';
import { unwrapApiResponse } from './responseUtils'
export const locationApi = {
  getProvinces() {
    return axios.get('/locations/provinces').then(unwrapApiResponse);
  },
  getDistricts(provinceCode) {
    return axios.get('/locations/districts', {
      params: { provinceCode }
    }).then(unwrapApiResponse);
  },
  getWards(districtCode) {
    return axios.get('/locations/wards', {
      params: { districtCode }
    }).then(unwrapApiResponse);
  }
};
