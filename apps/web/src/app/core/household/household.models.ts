export interface Household {
  id: number;
  name: string;
  countryCode: string;
  currency: string;
  locale: string;
  ownerId: number;
  createdAt: string;
}

export interface HouseholdMember {
  id: number;
  userId: number | null;
  displayName: string;
  ageGroup: 'ADULT' | 'TEEN' | 'CHILD' | 'INFANT';
  sex: string | null;
  activityLevel: string | null;
  notes: string | null;
  createdAt: string;
}

export interface HouseholdDetail {
  household: Household;
  members: HouseholdMember[];
}
