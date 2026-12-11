import { ChangeDetectionStrategy, Component } from '@angular/core';

/** Original vector artwork: no external requests, layout shift or licensed photo dependency. */
@Component({
  selector: 'app-kitchen-illustration',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block' },
  template: ` <svg viewBox="0 0 540 480" fill="none" aria-hidden="true" class="h-auto w-full">
    <ellipse cx="270" cy="426" rx="196" ry="23" fill="#b9a885" opacity=".16" />
    <path
      d="M46 130C22 42 183 24 273 52s203 3 227 110-15 242-134 258S78 381 56 288s14-70-10-158Z"
      fill="#e8eddf"
    />
    <path
      d="m440 65-23 91m40-80-25 83m-6-88-23 82"
      stroke="#68765b"
      stroke-width="4"
      stroke-linecap="round"
    />
    <path d="m420 145-53 173" stroke="#68765b" stroke-width="9" stroke-linecap="round" />
    <circle cx="264" cy="242" r="156" fill="#d7c8aa" opacity=".35" />
    <circle cx="264" cy="234" r="157" fill="#fffdf7" />
    <circle cx="264" cy="234" r="133" stroke="#e5dbc9" stroke-width="2" />
    <circle cx="264" cy="234" r="112" fill="#c88542" />
    <circle cx="264" cy="234" r="101" fill="#e7b66e" />
    @for (p of vegetables; track $index) {
      <ellipse
        [attr.cx]="p[0]"
        [attr.cy]="p[1]"
        rx="24"
        ry="10"
        [attr.transform]="'rotate(' + p[2] + ' ' + p[0] + ' ' + p[1] + ')'"
        [attr.fill]="p[3]"
      />
    }
    @for (p of grains; track $index) {
      <circle [attr.cx]="p[0]" [attr.cy]="p[1]" r="6" fill="#f6da9e" />
    }
    <path
      d="M244 203q-14-33 8-39 14 18-8 39m18 26q32-21 35-3-16 15-35 3m-20 30q-36-3-28-20 24-6 28 20"
      fill="#3f7046"
    />
    <path
      d="m83 352 30-24m-23 1 23 18m306 9 25 13m-21-24 8 31"
      stroke="#45643f"
      stroke-width="6"
      stroke-linecap="round"
    />
    <circle cx="101" cy="102" r="31" fill="#e4a54a" />
    <path d="M101 76v52m-25-26h50m-43-18 36 36m-36 0 36-36" stroke="#fff3c3" stroke-width="3" />
    <path d="M145 407c-40 0-49-36-39-56 26 2 47 28 39 56Z" fill="#7c965c" />
  </svg>`,
})
export class KitchenIllustrationComponent {
  readonly vegetables = [
    [221, 189, -25, '#c85435'],
    [308, 192, 25, '#71934e'],
    [320, 251, 85, '#cd6537'],
    [208, 251, -45, '#6d8844'],
    [275, 292, -20, '#b75935'],
    [279, 225, 45, '#e7d8a5'],
  ];
  readonly grains = [
    [228, 216],
    [244, 278],
    [290, 181],
    [301, 273],
    [196, 229],
    [280, 260],
    [258, 187],
    [328, 221],
    [237, 243],
  ];
}
