import { Component, Injectable, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import {
  MAT_DIALOG_DATA,
  MatDialog,
  MatDialogModule,
  MatDialogRef,
} from '@angular/material/dialog';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Observable } from 'rxjs';
import { Actions, errorMessage } from '../core/ui';
import { Icon, IconName } from './icon';

export interface Field {
  key: string;
  label: string;
  type?:
    'text' | 'email' | 'tel' | 'number' | 'datetime-local' | 'textarea' | 'select' | 'multiselect';
  value?: string | number | boolean | null;
  options?: { value: string | number | boolean | null; label: string }[];
  optional?: boolean;
  min?: number;
  hint?: string;
  /** The field is hidden, and not required, while this returns false. */
  showIf?: (values: FormValues) => boolean;
}

// Values are checked again by the API.
// eslint-disable-next-line @typescript-eslint/no-explicit-any
export type FormValues = Record<string, any>;

export interface FormRequest<T> {
  title: string;
  text?: string;
  fields?: Field[];
  /** Label of the main button. */
  submit: string;
  icon?: IconName;
  /** Message shown after success. */
  done: string;
  save: (values: FormValues) => Observable<T>;
}

/** Small forms and confirmations. The dialog stays open, with its content, if saving fails. */
@Component({
  imports: [ReactiveFormsModule, MatDialogModule, MatInputModule, MatSelectModule, Icon],
  template: `
    <h2 mat-dialog-title>{{ data.title }}</h2>
    <form [formGroup]="form" (ngSubmit)="submit()">
      <mat-dialog-content class="stack">
        @if (data.text) {
          <p>{{ data.text }}</p>
        }
        @for (f of fields; track f.key) {
          @if (form.controls[f.key].enabled) {
            <mat-form-field>
              <mat-label>{{ f.label }}</mat-label>
              @switch (f.type) {
                @case ('select') {
                  <mat-select [formControlName]="f.key">
                    @for (o of f.options; track o.value) {
                      <mat-option [value]="o.value">{{ o.label }}</mat-option>
                    }
                  </mat-select>
                }
                @case ('multiselect') {
                  <mat-select multiple [formControlName]="f.key">
                    @for (o of f.options; track o.value) {
                      <mat-option [value]="o.value">{{ o.label }}</mat-option>
                    }
                  </mat-select>
                }
                @case ('textarea') {
                  <textarea matInput rows="3" [formControlName]="f.key"></textarea>
                }
                @case ('number') {
                  <input matInput type="number" step="any" [formControlName]="f.key" />
                }
                @default {
                  <input matInput [type]="f.type ?? 'text'" [formControlName]="f.key" />
                }
              }
              @if (f.hint) {
                <mat-hint>{{ f.hint }}</mat-hint>
              }
              <mat-error>{{ problem(f) }}</mat-error>
            </mat-form-field>
          }
        }
        @if (error()) {
          <p class="error" role="alert">{{ error() }}</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button type="button" class="btn quiet" mat-dialog-close>Close</button>
        <button type="submit" class="btn main" [disabled]="saving()">
          @if (data.icon; as icon) {
            <app-icon [name]="icon" />
          }
          {{ data.submit }}
        </button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    mat-form-field {
      margin-top: 6px;
    }
    mat-dialog-actions {
      padding: 12px 24px 20px;
      gap: 8px;
    }
  `,
})
export class FormDialog {
  protected readonly data = inject<FormRequest<unknown>>(MAT_DIALOG_DATA);
  protected readonly fields = this.data.fields ?? [];
  protected readonly saving = signal(false);
  protected readonly error = signal('');
  protected readonly form = new FormGroup<Record<string, FormControl>>({});
  private readonly ref = inject(MatDialogRef);

  constructor() {
    for (const f of this.fields) {
      const rules = [];
      if (!f.optional) rules.push(Validators.required);
      if (f.min !== undefined) rules.push(Validators.min(f.min));
      if (f.type === 'email') rules.push(Validators.email);
      this.form.addControl(f.key, new FormControl(f.value ?? null, rules));
    }
    this.toggleFields();
    this.form.valueChanges.subscribe(() => this.toggleFields());
  }

  private toggleFields() {
    for (const f of this.fields) {
      if (!f.showIf) continue;
      const control = this.form.controls[f.key];
      const visible = f.showIf(this.form.getRawValue());
      if (visible && control.disabled) control.enable({ emitEvent: false });
      if (!visible && control.enabled) control.disable({ emitEvent: false });
    }
  }

  protected problem(f: Field): string {
    const errors = this.form.controls[f.key].errors;
    if (errors?.['email']) return 'Enter a valid email address';
    if (errors?.['min']) return `The minimum is ${f.min}`;
    return 'This field is required';
  }

  protected submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) return;
    this.saving.set(true);
    this.data.save(this.form.value).subscribe({
      next: (result) => this.ref.close({ result }),
      error: (e) => {
        this.saving.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}

@Injectable({ providedIn: 'root' })
export class Forms {
  private readonly dialog = inject(MatDialog);
  private readonly actions = inject(Actions);

  open<T>(data: FormRequest<T>, then?: (result: T) => void) {
    this.dialog
      .open(FormDialog, {
        data,
        width: '520px',
        // A click outside must not erase typed text.
        disableClose: !!data.fields?.length,
      })
      .afterClosed()
      .subscribe((closed?: { result: T }) => {
        if (!closed) return;
        this.actions.say(data.done);
        then?.(closed.result);
      });
  }
}
