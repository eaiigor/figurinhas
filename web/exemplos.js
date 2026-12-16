// Desenhos de exemplo. Cada um tem o fundo separado do personagem,
// e é isso que faz o "Automático" funcionar neles aqui na web.
const T = 'stroke="#1A1B26" stroke-width="14" stroke-linecap="round" stroke-linejoin="round"';

// Óculos pixelado: cada quadradinho tem 22 de lado.
const OCULOS = [
  'PPPPPPPPPPPPPPPPPPPP',
  '..PPBPBPPP..PPBPBPPP',
  '..PBPBPPPP..PBPBPPPP',
  '...PPPPPP....PPPPPP.',
  '....PPPP......PPPP..',
];
const pixels = (x0, y0, lado) => OCULOS.flatMap((linha, y) => [...linha].map((c, x) => (c === '.' ? ''
  : `<rect shape-rendering="crispEdges" x="${x0 + x * lado}" y="${y0 + y * lado}" width="${lado + 1}" height="${lado + 1}" fill="${c === 'P' ? '#1A1B26' : '#fff'}"/>`))).join('');

export const EXEMPLOS = [
  {
    id: 'doguinho', nome: 'Doguinho', frase: 'muito uau',
    fundo: `<rect width="900" height="900" fill="#8EE3B5"/><rect y="610" width="900" height="290" fill="#FF8F80"/>
      <path d="M0 610H900" stroke="#1A1B26" stroke-width="10"/><circle cx="140" cy="170" r="70" fill="#FFE14D"/>`,
    sujeito: `
      <path d="M235 840Q215 600 450 600T665 840Z" fill="#E9A84C" ${T}/>
      <path d="M335 833Q325 640 450 640T565 833Z" fill="#FFF1D6"/>
      <path d="M222 330Q190 150 235 95Q262 78 360 190Q450 165 540 190Q638 78 665 95Q710 150 678 330Q745 440 700 540Q640 660 450 660T200 540Q155 440 222 330Z" fill="#E9A84C" ${T}/>
      <path d="M250 235Q238 165 252 138Q272 150 318 205ZM650 235Q662 165 648 138Q628 150 582 205Z" fill="#B9742B"/>
      <path d="M207 480Q255 400 350 440Q395 400 450 395T550 440Q645 400 693 480Q700 530 690 545Q630 650 450 650T210 545Q200 530 207 480Z" fill="#FFF1D6"/>
      <ellipse cx="335" cy="290" rx="38" ry="18" fill="#FFF1D6" transform="rotate(-14 335 290)"/><ellipse cx="565" cy="290" rx="38" ry="18" fill="#FFF1D6" transform="rotate(14 565 290)"/>
      <path d="M278 378Q335 318 392 378Q335 415 278 378ZM508 378Q565 318 622 378Q565 415 508 378Z" fill="#fff" ${T}/>
      <circle cx="362" cy="372" r="23" fill="#1A1B26"/><circle cx="592" cy="372" r="23" fill="#1A1B26"/>
      <circle cx="369" cy="363" r="7" fill="#fff"/><circle cx="599" cy="363" r="7" fill="#fff"/>
      <path d="M398 455Q450 430 502 455Q500 500 450 512Q400 500 398 455Z" fill="#1A1B26"/><ellipse cx="437" cy="460" rx="16" ry="7" fill="#fff" opacity=".55"/>
      <path d="M450 512V545Q405 592 345 560M450 545Q505 592 572 545" fill="none" ${T}/>
      <path d="M395 835V775M505 835V775" fill="none" ${T}/>`,
  },
  {
    id: 'capivara', nome: 'Capivara', frase: 'RELAXA, PÔ',
    fundo: `<rect width="900" height="900" fill="#FFB566"/><circle cx="450" cy="420" r="330" fill="#FFE14D"/>
      <path d="M0 720Q75 680 150 720T300 720T450 720T600 720T750 720T900 720V900H0Z" fill="#5AC8FF"/>`,
    sujeito: `
      <path d="M170 840Q150 560 330 520H570Q750 560 730 840Z" fill="#A8703C" ${T}/>
      <path d="M262 255Q215 235 222 185Q240 145 300 172ZM638 255Q685 235 678 185Q660 145 600 172Z" fill="#8A5729" ${T}/>
      <path d="M250 300Q260 165 450 165T650 300L672 560Q672 690 450 690T228 560Z" fill="#B97F48" ${T}/>
      <path d="M262 505Q275 440 450 440T638 505L642 565Q635 665 450 665T258 565Z" fill="#8A5729"/>
      <path d="M385 495Q395 475 415 490M515 495Q505 475 485 490" fill="none" ${T}/>
      <path d="M450 530V575Q400 625 340 592M450 575Q500 625 560 592" fill="none" ${T}/>
      ${pixels(230, 300, 22)}
      <circle cx="450" cy="108" r="66" fill="#FF8A1F" ${T}/><path d="M452 45Q470 5 525 15Q520 60 452 45Z" fill="#3DAF6C" ${T}/>
      <path d="M418 85Q430 70 446 70" fill="none" stroke="#fff" stroke-width="11" stroke-linecap="round" opacity=".8"/>
      <path d="M330 836V760M570 836V760" fill="none" ${T}/>`,
  },
  {
    id: 'gato', nome: 'Gato triste', frase: 'TÔ ÓTIMO',
    fundo: `<rect width="900" height="900" fill="#C9B6FF"/><path d="M0 0H900V300H0z" fill="#9CC8FF"/><rect y="730" width="900" height="170" fill="#FF9EC4"/>`,
    sujeito: `
      <path d="M215 840Q190 600 400 590T600 840Z" fill="#F4F1EC" ${T}/>
      <path d="M175 345L160 130Q163 105 188 120L325 215H480L617 120Q642 105 645 130L630 345Q690 620 402 620T175 345Z" fill="#F4F1EC" ${T}/>
      <path d="M202 250L198 178L268 224ZM603 250L607 178L537 224Z" fill="#FF9EC4"/>
      <path d="M250 318Q280 285 330 292M555 318Q525 285 475 292" fill="none" ${T}/>
      <ellipse cx="300" cy="400" rx="58" ry="62" fill="#1A1B26"/><ellipse cx="505" cy="400" rx="58" ry="62" fill="#1A1B26"/>
      <circle cx="320" cy="375" r="21" fill="#fff"/><circle cx="525" cy="375" r="21" fill="#fff"/><circle cx="280" cy="425" r="12" fill="#fff"/><circle cx="485" cy="425" r="12" fill="#fff"/>
      <path d="M262 442Q300 475 340 442L335 470Q300 492 266 470ZM467 442Q505 475 545 442L540 470Q505 492 471 470Z" fill="#8FD8FF"/>
      <path d="M262 468Q225 545 250 568Q280 578 290 540T285 478ZM545 468Q580 545 555 568Q525 578 515 540T522 478Z" fill="#8FD8FF" stroke="#1A1B26" stroke-width="9" stroke-linejoin="round"/>
      <path d="M380 458H426L403 484Z" fill="#FF7EB6" stroke="#1A1B26" stroke-width="9" stroke-linejoin="round"/>
      <path d="M352 548Q378 512 403 530Q428 512 454 548" fill="none" ${T}/>
      <path d="M560 838Q590 740 640 700L735 790Q690 830 660 838Z" fill="#F4F1EC" ${T}/>
      <path d="M640 600Q665 570 665 520Q668 478 700 482Q735 490 728 545L722 590H800Q832 594 828 626Q826 640 815 645Q832 660 822 684Q816 696 803 698Q815 716 803 735Q796 745 782 746Q784 776 752 778H680Q630 770 620 720Q612 640 640 600Z" fill="#F4F1EC" ${T}/>
      <path d="M760 645H812M756 698H800M750 746H780" fill="none" ${T}/>`,
  },
];

export const svg = (miolo, lado = 900) => `<svg xmlns="http://www.w3.org/2000/svg" width="${lado}" height="${lado}" viewBox="0 0 900 900">${miolo}</svg>`;
