import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import type { components } from './generated/schema';

export type Schemas = components['schemas'];

export interface FounderGrade {
  band?: string;
  basis?: string;
  citations?: string[];
}

export interface IdeaGrade {
  idea?: string;
  nick?: FounderGrade;
  paul?: FounderGrade;
  zach?: FounderGrade;
  productMarketFit?: FounderGrade;
  forUs?: FounderGrade;
  market?: FounderGrade;
}

export type GradedTurn = Schemas['IdeaTurn'] & { grades?: IdeaGrade[] };

export type GradedReading = Omit<Schemas['IdeaReading'], 'turns'> & { turns?: GradedTurn[] };

@Injectable({ providedIn: 'root' })
export class LabApi {
  private readonly http = inject(HttpClient);

  job(id: string): Observable<Schemas['JobResponse']> {
    return this.http.get<Schemas['JobResponse']>(`/api/v1/research-jobs/${id}`);
  }

  findings(directionId: string): Observable<Schemas['FindingsPage']> {
    return this.http.get<Schemas['FindingsPage']>(`/api/v1/directions/${directionId}/findings`);
  }

  ideas(): Observable<Schemas['IdeaChatPage']> {
    return this.http.get<Schemas['IdeaChatPage']>('/api/v1/ideas');
  }

  idea(id: string): Observable<GradedReading> {
    return this.http.get<GradedReading>(`/api/v1/ideas/${id}`);
  }

  deleteIdea(id: string): Observable<void> {
    return this.http.delete<void>(`/api/v1/ideas/${id}`);
  }

  researchIdea(prompt: string, model?: string): Observable<GradedReading> {
    return this.http.post<GradedReading>('/api/v1/ideas', this.ideaBody(prompt, model));
  }

  continueIdea(id: string, prompt: string, model?: string): Observable<GradedReading> {
    return this.http.post<GradedReading>(`/api/v1/ideas/${id}/turns`, this.ideaBody(prompt, model));
  }

  model(): Observable<Schemas['ModelResponse']> {
    return this.http.get<Schemas['ModelResponse']>('/api/v1/model');
  }

  private ideaBody(prompt: string, model?: string): { prompt: string; model?: string } {
    const picked = model?.trim();
    if (!picked) {
      return { prompt };
    }
    return { prompt, model: picked };
  }
}
