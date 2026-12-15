// 실제 공개 신원·홈·탐색·검색 HTTP 표본을 기존 OpenAPI에 대조한다.
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '../..');
const Ajv = require(path.join(root, 'FE/node_modules/ajv'));
const document = JSON.parse(fs.readFileSync(path.join(root, 'AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json'), 'utf8'));
const ajv = new Ajv({allErrors: true, nullable: true, jsonPointers: true, logger: false});
const cache = new Map();

// 실패 위치만 보고하고 응답 원문을 출력하지 않는다.
function validate(schema, value) {
  const key = JSON.stringify(schema);
  if (!cache.has(key)) cache.set(key, ajv.compile({...schema, components: document.components}));
  const check = cache.get(key);
  if (!check(value)) throw new Error(check.errors.map(e => e.dataPath + ':' + e.keyword).join(','));
}

const base = '/v1/identities/{kind}/{identityId}';
const identityPaths = ['', '/stories', '/lists', '/relationships'].map(suffix => base + suffix);
const topic = '/v1/topics/{topicId}';
const topicStories = topic + '/stories';
const curation = '/v1/curations/{curationId}';
const feed = '/v1/feed';
const explore = '/v1/explore';
const search = '/v1/search';
const paths = [...identityPaths, topic, topicStories, curation, feed, explore, search];
const searchKinds = {
  stories: 'PageStoryCard',
  people: 'PagePublicIdentity',
  publications: 'PagePublicIdentity',
  topics: 'PageTopic',
  lists: 'PageList',
};
const samples = JSON.parse(fs.readFileSync(0, 'utf8'));
const observed = new Map();
const searchObserved = new Map();

// 실제 경로 값과 성공한 query를 OpenAPI의 선언 타입으로 확인한다.
function validateRequest(op, match, rawQuery) {
  const query = new URLSearchParams(rawQuery ?? '');
  const parameters = op.parameters ?? [];
  for (const [key] of query) {
    if (query.getAll(key).length !== 1 || !parameters.some(p => p.in === 'query' && p.name === key)) {
      throw new Error('Invalid successful query');
    }
  }
  for (const parameter of parameters) {
    const {in: location, name, schema, required} = parameter;
    let value = location === 'path' ? match[name === 'kind' ? 1 : 2] : query.get(name);
    if (value === null) {
      if (required) throw new Error('Missing parameter');
      continue;
    }
    if (schema.type === 'integer') {
      if (!/^-?[0-9]+$/.test(value)) throw new Error('Invalid integer');
      value = Number(value);
    }
    if (schema['x-length-unit'] === 'UTF-16' && value.length > schema.maxLength) throw new Error('UTF-16 query too long');
    validate(schema, value);
  }
}

// 실제 검색 종류와 응답 DTO를 결속하여 union의 다른 분기가 통과하지 않게 한다.
function validateSearch(kind, value) {
  const name = searchKinds[kind];
  if (!name) throw new Error('Unknown search kind');
  const declared = document.paths[search].get.responses['200'].content['application/json'].schema.anyOf;
  const schema = declared.find(branch => branch.$ref === '#/components/schemas/' + name);
  if (!schema) throw new Error('Undocumented search success branch');
  validate(schema, value);
  if (kind === 'people' || kind === 'publications') {
    const identityKind = kind === 'people' ? 'writer' : 'publication';
    if (value.items.some(item => item.identity.kind !== identityKind)) throw new Error('Wrong search identity kind');
  }
}

for (const sample of samples) {
  const identity = sample.path.match(/^\/v1\/identities\/([^/]+)\/([^/]+)(\/stories|\/lists|\/relationships)?$/);
  const match = identity ?? sample.path.match(/^\/v1\/(topics|curations)\/([^/]+)(\/stories)?$/);
  const endpoint = match ? (identity ? base : match[1] === 'topics' ? topic : curation) + (match[3] ?? '') : sample.path;
  if (!paths.includes(endpoint)) throw new Error('Unknown discovery sample');
  const op = document.paths[endpoint].get;
  const response = op.responses[String(sample.status)];
  if (!response) throw new Error('Undocumented status: ' + sample.status);
  validate(response.content['application/json'].schema, sample.response);
  if (sample.status === 200) {
    validateRequest(op, match, sample.query);
    if (endpoint === search) {
      const kind = new URLSearchParams(sample.query).get('kind');
      validateSearch(kind, sample.response);
      const current = searchObserved.get(kind);
      if (!current || coverage(sample.response) > coverage(current)) searchObserved.set(kind, sample.response);
    }
    const current = observed.get(endpoint);
    if (!current || coverage(sample.response) > coverage(current)) observed.set(endpoint, sample.response);
  }
}

// 위반 반례에 쓸 채워진 표본을 빈 응답보다 우선한다.
function coverage(sample) {
  return sample.items?.length ?? sample.previewStories?.length ?? sample.related?.length ?? sample.staffPicks?.length ?? 0;
}

let rejected = 0;
// 성공 표본을 변형하여 필수 필드 누락과 틀린 타입을 실제 검사기로 거절한다.
function reject(schema, original, mutate) {
  const copy = JSON.parse(JSON.stringify(original));
  mutate(copy);
  try {
    validate(schema, copy);
  } catch (_) {
    rejected++;
    return;
  }
  throw new Error('Discovery counterexample accepted');
}

for (const endpoint of paths) {
  if (!observed.has(endpoint)) throw new Error('Missing success coverage: ' + endpoint);
  const value = observed.get(endpoint);
  const schema = document.paths[endpoint].get.responses['200'].content['application/json'].schema;
  if (endpoint === base) {
    reject(schema, value, v => { delete v.pronouns; });
    reject(schema, value, v => { v.identity.kind = 'topic'; });
    reject(schema, value, v => { v.canReadLists = null; });
    if (value.identity.kind === 'writer') reject(schema, value, v => { v.membership = null; });
  } else if (endpoint === topic) {
    reject(schema, value, v => { v.topic = null; });
    reject(schema, value, v => { delete v.related; });
    reject(schema, value, v => { v.storyCount = '1'; });
  } else if (endpoint === curation) {
    if (!value.previewStories.length) throw new Error('Missing populated curation');
    reject(schema, value, v => { v.curator.kind = 'topic'; });
    reject(schema, value, v => { v.previewStories = null; });
    reject(schema, value, v => { v.listId = null; });
  } else if (endpoint === explore) {
    if (!value.staffPicks.length) throw new Error('Missing populated Explore coverage');
    reject(schema, value, v => { delete v.more.publications; });
    reject(schema, value, v => { v.staffPicks = null; });
    reject(schema, value, v => { v.topics = 'topics'; });
  } else {
    if (!value.items.length) throw new Error('Missing populated success coverage');
    reject(schema, value, v => { delete v.snapshot; });
    reject(schema, value, v => { v.total = '1'; });
    if (endpoint === topicStories) reject(schema, value, v => { v.items[0].viewed = null; });
    if (endpoint === base + '/stories') reject(schema, value, v => { v.pinnedIds = null; });
    if (endpoint.endsWith('/lists')) reject(schema, value, v => { v.items[0].itemCount = null; });
    if (endpoint.endsWith('/relationships')) reject(schema, value, v => { delete v.items[0].relationship.version; });
  }
}

for (const kind of Object.keys(searchKinds)) {
  const value = searchObserved.get(kind);
  if (!value?.items.length) throw new Error('Missing populated search coverage: ' + kind);
  const other = searchObserved.get(kind === 'topics' ? 'stories' : 'topics');
  try {
    validateSearch(kind, other);
    throw new Error('Search accepted a different DTO');
  } catch (failure) {
    if (failure.message === 'Search accepted a different DTO') throw failure;
    rejected++;
  }
}
try {
  validateSearch('people', searchObserved.get('publications'));
  throw new Error('People search accepted a Publication');
} catch (failure) {
  if (failure.message === 'People search accepted a Publication') throw failure;
  rejected++;
}
console.log('Discovery HTTP samples=' + samples.length + ' operations=' + observed.size + ' rejected=' + rejected + ' searchKinds=' + searchObserved.size);

// 실제 정상 응답을 통과한 경로를 계약 식별자로 연결한다.
console.log(JSON.stringify({operationIds:[...observed.keys()].map(endpoint => document.paths[endpoint].get['x-api-id']).sort(),samples:samples.length,counterexamples:rejected,result:'passed'}));
