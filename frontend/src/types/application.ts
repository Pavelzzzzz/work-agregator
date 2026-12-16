export interface Resume {
  id: string;
  userId: string;
  fileName: string;
  filePath: string;
  content: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ApplicationView {
  id: string;
  vacancyId: string;
  vacancyTitle: string | null;
  companyName: string | null;
  vacancyUrl: string | null;
  status: string;
  coverLetter: string | null;
  sentAt: string | null;
  createdAt: string;
}

export interface ApplicationHistory {
  id: string;
  applicationId: string;
  coverLetter: string;
  version: number;
  createdAt: string;
}
