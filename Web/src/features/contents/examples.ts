export interface ContentExample {
  id: string;
  topic: string;
  title: string;
  description: string;
  author: string;
  initials: string;
  image: string;
  paragraphs: string[];
  question: string;
}

// 소개 화면의 예시 글은 실제 수집 기사나 발행된 AI 콘텐츠와 구분한다.
export const contentExamples: ContentExample[] = [
  {
    id: 'interest',
    author: '서윤', initials: 'SY', image: '/images/content-interest.jpg',
    topic: '금리와 일상',
    title: '금리가 바뀌면,\n누구의 일상이 달라질까.',
    description: '하나의 숫자가 서로 다른 사람에게 어떤 의미가 되는지 생각해 봅니다.',
    paragraphs: [
      '금리가 변했다는 한 줄의 소식을 떠올려 보세요. 같은 소식을 읽어도 누군가는 예금을, 누군가는 대출을, 누군가는 새로운 사업을 생각합니다.',
      '변화의 방향만으로 모두의 상황을 설명할 수는 없습니다. 계약 조건과 시점, 각자가 놓인 상황을 함께 살펴봐야 합니다.',
      'Kostolany가 다루려는 것은 이런 맥락입니다. 한 가지 결론을 서둘러 내리기보다, 같은 소식이 서로 다른 사람에게 어떻게 읽힐 수 있는지 질문합니다.',
    ],
    question: '나는 이 소식을 누구의 입장에서 읽고 있을까?',
  },
  {
    id: 'prices',
    author: '민재', initials: 'MJ', image: '/images/content-prices.jpg',
    topic: '물가와 생활',
    title: '물가를 읽을 때,\n숫자 옆에 놓아둘 질문.',
    description: '무엇을, 언제와 비교한 숫자인지. 익숙한 표현부터 다시 들여다봅니다.',
    paragraphs: [
      '생활 속에서 체감하는 가격과 경제 소식에 등장하는 숫자가 다르게 느껴질 때가 있습니다. 그 차이를 이해하려면 먼저 숫자가 무엇을 설명하는지 확인해야 합니다.',
      '어떤 품목을 모은 것인지, 어느 시점과 비교한 것인지, 전체 평균인지 특정 항목인지에 따라 같은 표현도 다르게 읽힙니다.',
      '복잡한 용어를 외우는 것보다, 글을 읽으며 이런 질문을 하나씩 붙여 보는 데서 이해가 시작됩니다.',
    ],
    question: '이 숫자가 보여주는 것과 보여주지 않는 것은 무엇일까?',
  },
  {
    id: 'business',
    author: '지우', initials: 'JW', image: '/images/content-business.jpg',
    topic: '기업과 변화',
    title: '기업의 이야기를\n한 줄로 요약할 수 있을까.',
    description: '결과를 보여주는 숫자와 그 뒤에 있는 여러 가능성을 함께 읽습니다.',
    paragraphs: [
      '어떤 기업에 관한 글을 읽을 때, 눈에 띄는 숫자 하나가 전체 이야기를 대신하기 쉽습니다. 하지만 한 시점의 결과만으로 과정까지 알 수 있는 것은 아닙니다.',
      '어떤 변화가 있었는지, 비교 기준은 같은지, 아직 확인하지 못한 것은 무엇인지 차례로 살펴볼 수 있습니다.',
      '해석은 질문을 넓히는 출발점입니다. 글에 적힌 사실과 그 사실을 설명하는 의견을 나누어 읽으면 자신의 생각을 정리하기가 조금 더 쉬워집니다.',
    ],
    question: '확인된 사실과 내가 덧붙인 해석을 구분할 수 있을까?',
  },
];
