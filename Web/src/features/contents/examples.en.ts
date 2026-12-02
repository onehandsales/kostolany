import type { ContentExample } from './examples';

export const englishExamples: ContentExample[] = [
  {
    id: 'interest', topic: 'Rates & everyday life', title: 'When rates change,\nwhose life changes?',
    author: 'Seoyun', initials: 'SY', image: '/images/content-interest.jpg',
    description: 'What one number can mean to different people.',
    paragraphs: [
      'Imagine a headline announcing a change in interest rates. Some readers think about savings, others about loans, and others about starting a business.',
      'The direction of a change cannot explain everyone’s situation. Contract terms, timing and individual circumstances all matter.',
      'This is the context Kostolany explores. Before settling on one conclusion, we ask how different people might read the same story.',
    ],
    question: 'Whose perspective am I reading this story from?',
  },
  {
    id: 'prices', topic: 'Prices & everyday life', title: 'Reading prices?\nLook beyond the number.',
    author: 'Minjae', initials: 'MJ', image: '/images/content-prices.jpg',
    description: 'What is being measured, and compared with when?',
    paragraphs: [
      'The prices you notice in everyday life may feel different from the numbers in economic reports. To understand the gap, first ask what each number describes.',
      'Which items are included? What period is being compared? Is it an overall average or one particular item? The answers change how a number should be read.',
      'Understanding starts with asking these questions as you read, rather than memorizing complicated terms.',
    ],
    question: 'What does this number reveal, and what does it leave out?',
  },
  {
    id: 'business', topic: 'Business & change', title: 'Can one line tell\na company’s story?',
    author: 'Jiwoo', initials: 'JW', image: '/images/content-business.jpg',
    description: 'Read the result alongside the possibilities behind it.',
    paragraphs: [
      'When reading about a company, one striking number can seem to tell the whole story. But a result at one point in time does not explain the process behind it.',
      'Consider what changed, whether the comparison is fair, and what remains unknown.',
      'An interpretation is a starting point for more questions. Separating reported facts from the opinions used to explain them helps you form your own view.',
    ],
    question: 'Can I separate the facts from the interpretation I have added?',
  },
];
