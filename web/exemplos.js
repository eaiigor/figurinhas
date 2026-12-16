// Desenhos de exemplo. Cada um tem o fundo separado do personagem,
// e é isso que faz o "Automático" funcionar neles aqui na web.
const T = 'stroke="#1A1B26" stroke-width="14" stroke-linecap="round" stroke-linejoin="round"';

export const EXEMPLOS = [
  {
    id: 'gato', nome: 'Gato', frase: 'BOM DIA',
    fundo: `<rect width="900" height="900" fill="#9CC8FF"/><circle cx="730" cy="170" r="85" fill="#FFE14D"/>
      <path d="M0 640Q230 540 460 630T900 600V900H0z" fill="#8EE3B5"/>`,
    sujeito: `
      <path d="M655 745Q800 730 775 590Q765 530 715 545" fill="none" stroke="#1A1B26" stroke-width="74" stroke-linecap="round"/>
      <path d="M655 745Q800 730 775 590Q765 530 715 545" fill="none" stroke="#FF9F43" stroke-width="46" stroke-linecap="round"/>
      <path d="M270 835Q235 560 450 560T630 835Z" fill="#FF9F43" ${T}/>
      <path d="M365 828Q355 660 450 660T535 828Z" fill="#FFF3E0"/>
      <path d="M235 330L225 115Q228 95 250 108L400 205H500L650 108Q672 95 675 115L665 330Q715 600 450 600T235 330Z" fill="#FF9F43" ${T}/>
      <path d="M272 235L268 165L335 210ZM628 235L632 165L565 210Z" fill="#FF9EC4"/>
      <path d="M450 215V290M395 222L405 275M505 222L495 275" fill="none" stroke="#D9722B" stroke-width="20" stroke-linecap="round"/>
      <ellipse cx="450" cy="490" rx="105" ry="75" fill="#FFF3E0"/>
      <ellipse cx="350" cy="385" rx="36" ry="44" fill="#1A1B26"/><ellipse cx="550" cy="385" rx="36" ry="44" fill="#1A1B26"/>
      <circle cx="363" cy="367" r="13" fill="#fff"/><circle cx="563" cy="367" r="13" fill="#fff"/>
      <path d="M425 442H475L450 470Z" fill="#1A1B26" stroke="#1A1B26" stroke-width="10" stroke-linejoin="round"/>
      <path d="M450 470V490Q425 525 395 500M450 490Q475 525 505 500" fill="none" ${T}/>
      <path d="M300 460L190 440M300 490L195 510M600 460L710 440M600 490L705 510" fill="none" stroke="#1A1B26" stroke-width="9" stroke-linecap="round"/>
      <path d="M390 832V775M510 832V775" fill="none" ${T}/>`,
  },
  {
    id: 'cacto', nome: 'Cacto', frase: 'me abraça',
    fundo: `<rect width="900" height="900" fill="#FFB566"/><circle cx="450" cy="390" r="310" fill="#FFE14D"/><rect y="730" width="900" height="170" fill="#FF8F80"/>`,
    sujeito: `
      <path d="M340 480H250Q190 480 190 420V340Q190 300 225 300T260 340V400Q260 412 275 412H340ZM560 530H650Q715 530 715 465V395Q715 355 680 355T645 395V450Q645 462 630 462H560Z" fill="#3DAF6C" ${T}/>
      <path d="M325 690V245Q325 110 450 110T575 245V690Z" fill="#3DAF6C" ${T}/>
      <path d="M390 190V250M510 190V250M390 560V620M510 560V620M450 165V205M450 590V640" fill="none" stroke="#1F7A46" stroke-width="13" stroke-linecap="round"/>
      <path d="M450 120Q395 90 420 55Q440 35 455 60Q480 35 500 60Q515 95 450 120Z" fill="#FF7EB6" ${T}/>
      <circle cx="395" cy="375" r="23" fill="#1A1B26"/><circle cx="505" cy="375" r="23" fill="#1A1B26"/>
      <circle cx="403" cy="366" r="8" fill="#fff"/><circle cx="513" cy="366" r="8" fill="#fff"/>
      <ellipse cx="365" cy="425" rx="24" ry="15" fill="#FF9EC4"/><ellipse cx="535" cy="425" rx="24" ry="15" fill="#FF9EC4"/>
      <path d="M415 420Q450 465 485 420" fill="none" ${T}/>
      <path d="M300 715H600L570 845H330Z" fill="#E8623D" ${T}/><rect x="275" y="655" width="350" height="72" rx="16" fill="#FF8F6B" ${T}/>`,
  },
  {
    id: 'cafe', nome: 'Café', frase: 'só mais 5 min',
    fundo: `<rect width="900" height="900" fill="#C9B6FF"/><path d="M0 0H900V250H0z" fill="#B09AF5"/><rect y="690" width="900" height="210" fill="#FF9EC4"/>`,
    sujeito: `
      <path d="M640 420H705Q795 420 795 525T705 630H630" fill="none" stroke="#1A1B26" stroke-width="78" stroke-linejoin="round"/>
      <path d="M640 420H705Q795 420 795 525T705 630H630" fill="none" stroke="#fff" stroke-width="50"/>
      <path d="M190 325H660V650Q660 790 520 790H330Q190 790 190 650Z" fill="#fff" ${T}/>
      <ellipse cx="425" cy="325" rx="235" ry="58" fill="#fff" ${T}/><ellipse cx="425" cy="332" rx="195" ry="36" fill="#7A4628"/>
      <path d="M310 510Q345 545 380 510M470 510Q505 545 540 510" fill="none" ${T}/>
      <ellipse cx="300" cy="585" rx="32" ry="19" fill="#FF9EC4"/><ellipse cx="550" cy="585" rx="32" ry="19" fill="#FF9EC4"/>
      <ellipse cx="425" cy="607" rx="24" ry="30" fill="#1A1B26"/>
      <path d="M340 245Q300 195 340 150T340 60M500 245Q460 195 500 150T500 60" fill="none" stroke="#1A1B26" stroke-width="40" stroke-linecap="round"/>
      <path d="M340 245Q300 195 340 150T340 60M500 245Q460 195 500 150T500 60" fill="none" stroke="#fff" stroke-width="18" stroke-linecap="round"/>`,
  },
];

export const svg = (miolo, lado = 900) => `<svg xmlns="http://www.w3.org/2000/svg" width="${lado}" height="${lado}" viewBox="0 0 900 900">${miolo}</svg>`;
