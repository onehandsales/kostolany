import type { PolicyContent } from './content';

// 한국어 초안의 의미와 미확정 상태를 유지하며 새 운영 정책을 추가하지 않는다.
export const privacyPolicyEn: PolicyContent = {
  kind: 'privacy', title: 'Privacy Policy',
  description: 'How personal information is collected, used, retained and deleted.',
  sections: [
    {
      id: 'privacy-scope', title: 'About this policy',
      paragraphs: ['This is a draft Privacy Policy for Kostolany. Once the app’s features and data practices are finalized, the service provider will publish a final policy with operator details and an effective date.', 'Kostolany is preparing a free service where readers and writers can read, write and explore content interpreted with the help of AI.'],
    },
    {
      id: 'privacy-data', title: 'Information and purposes',
      paragraphs: ['The personal information needed for accounts, profiles, posts, comments, follows and usage history, including required and optional fields, will be determined during design. Unconfirmed items are not described as information currently collected.', 'The contact form on this support website does not send your input to a server or save it there. Choosing to send passes your message to your device’s email app. You complete sending in that app.'],
      bullets: ['When email support becomes available, the sender’s email address, message and attachments will be used to reply and handle the request.', 'Do not send passwords, verification codes or other information that is unnecessary for your request.', 'Your chosen language and light or dark appearance are saved on your device for use in the same browser. They are not sent to a server. Clearing this website’s browser data removes these preferences.', 'This website has no advertising or analytics tools connected. Any access logging by the hosting environment will be reviewed and documented before launch.'],
    },
    {
      id: 'privacy-sharing', title: 'Sharing and service providers',
      paragraphs: ['Hosting, email, authentication, storage, AI processing and any sharing of personal information with external services will be confirmed before launch. If processing is outsourced or information is shared with third parties or transferred abroad, the recipients, purposes, information involved and relevant details will be included here.', 'We do not assume that personal account information or private posts will be used to create AI content. The actual information processed and the basis for processing will be determined during feature design.'],
    },
    {
      id: 'privacy-retention', title: 'Retention and deletion',
      paragraphs: ['Retention periods, information deleted with an account, and information that must be retained separately by law will be confirmed before launch. This draft does not promise a specific retention period or immediate deletion.', 'The final policy will describe when and how data is deleted, how published content is handled, and the treatment of backups. Account deletion instructions are available on the support page.'],
    },
    {
      id: 'privacy-rights', title: 'Your information and requests',
      paragraphs: ['We plan to establish contact and identity verification procedures for requests to access, correct or delete personal information, or to stop its processing. The information needed to verify identity will be explained in the context of each request.', 'Age requirements, rules for children using the service and procedures involving legal guardians will be determined for the launch audience and actual signup process.'],
    },
    {
      id: 'privacy-contact', title: 'Operator and privacy contact',
      paragraphs: ['Operator details and a privacy contact will appear in the service information below. Requests cannot be submitted while the operator and contact address remain unconfirmed.', 'Before launch, we will confirm the effective date and how changes are announced, and update this policy to reflect actual operations.'],
    },
  ],
};

export const termsPolicyEn: PolicyContent = {
  kind: 'terms', title: 'Terms of Use',
  description: 'Conditions of use and principles for content on Kostolany.',
  sections: [
    {
      id: 'terms-service', title: 'Service and scope',
      paragraphs: ['This is a draft of Kostolany’s Terms of Use. The operator, who the terms apply to, the effective date and detailed conditions will be confirmed before launch.', 'Kostolany is preparing a free service for reading, writing and sharing perspectives. The planned launch service will not offer paid subscriptions or products for purchase.'],
    },
    {
      id: 'terms-account', title: 'Using your account',
      paragraphs: ['Keep your account information secure and do not use another person’s account without permission. Impersonation and misuse of accounts are not allowed.', 'Signup methods, age requirements, account recovery and restrictions will be defined for the features actually provided.'],
    },
    {
      id: 'terms-content', title: 'Your writing and content',
      paragraphs: ['Rights to content created by users, including posts and comments, remain with the respective rights holders. Do not post material that infringes another person’s copyright or privacy.', 'The permissions needed to store, display and distribute content, its visibility and its treatment after deletion will be confirmed before launch. This draft does not transfer users’ rights in their content to the service.'],
    },
    {
      id: 'terms-conduct', title: 'Community principles',
      paragraphs: ['To help people read and participate safely, we are preparing policies that prohibit the following content and conduct.'],
      bullets: ['Illegal content, copyright infringement and unauthorized disclosure of personal information', 'Content that harms others, including violence, hate, harassment and sexual exploitation', 'Impersonation, fraud, spam and interference with the service'],
    },
    {
      id: 'terms-reports', title: 'Reports and restrictions',
      paragraphs: ['We are preparing a way to report content or user misconduct through the support page. Include a link to the content or profile and explain your concern.', 'The criteria and procedures for reviewing reports, acting on content, blocking users, restricting accounts and handling appeals will be confirmed and explained before launch.'],
    },
    {
      id: 'terms-ai', title: 'Content created with AI',
      paragraphs: ['Kostolany plans to offer content that interprets economic and investment information with the help of AI. AI-generated content or interpretations may contain errors or omissions. They do not provide personalized investment advice or guarantee returns.', 'Source attribution, AI disclosures, correction requests and review procedures will be developed for the actual content service. Check original sources and relevant facts before making important decisions.'],
    },
    {
      id: 'terms-deletion', title: 'Account deletion and service changes',
      paragraphs: ['Instructions for requesting deletion of accounts and personal information are available on the support page. The final policy will explain how published content is handled and whether any information must be retained separately.', 'Notices of service changes or discontinuation, amendments to these terms, dispute procedures and applicable law will be determined for the operator and launch regions.'],
    },
  ],
};
