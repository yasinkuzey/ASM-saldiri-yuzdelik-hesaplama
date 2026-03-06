import axios from 'axios';

const API_BASE_URL = process.env.NEXT_PUBLIC_API_URL || 'http://localhost:8080';

export const api = {
  getDomains: () => axios.get(`${API_BASE_URL}/api/domains`).then(res => res.data),
  addDomain: (hostname: string, classification: string) =>
    axios.post(`${API_BASE_URL}/api/domains`, { hostname, classification }).then(res => res.data),
  getDomain: (id: string | number) => axios.get(`${API_BASE_URL}/api/domains/${id}`).then(res => res.data),

  getScans: (domainId: string | number) => axios.get(`${API_BASE_URL}/api/domains/${domainId}/scans`).then(res => res.data),
  getScan: (id: string | number) => axios.get(`${API_BASE_URL}/api/scans/${id}`).then(res => res.data),
  startScan: (domainId: string | number) => axios.post(`${API_BASE_URL}/api/domains/${domainId}/scans`).then(res => res.data),

  getAttackPaths: () => axios.get(`${API_BASE_URL}/api/attack-paths`).then((res: any) => res.data),
  getReportUrl: (scanId: string | number) => `${API_BASE_URL}/api/scans/${scanId}/report.pdf`,
};
