import { getServiceUrl } from '../api';
import RequestService from '../httpRequest';

const CHAT_TIMEOUT_MS = 180000;

function failResult(msg) {
  return { data: { code: -1, msg: msg || '' } };
}

function request(method, url, data, callback) {
  const builder = RequestService.sendRequest().url(url).method(method);
  if (data !== undefined && data !== null) {
    builder.data(data);
  }
  builder
    .success((res) => {
      RequestService.clearRequestTime();
      callback(res);
    })
    .fail((res) => {
      RequestService.clearRequestTime();
      callback(res);
    })
    .networkFail((err) => {
      console.error('大模型对话请求失败:', err);
      callback(failResult());
    })
    .send();
}

export default {
  /**
   * 当前默认主语言模型。失败也回调，避免页面一直停在加载态。
   */
  model(callback) {
    request('GET', `${getServiceUrl()}/llm-chat/model`, null, callback);
  },

  /** 当前用户的对话列表，按最近更新时间倒序。 */
  list(callback) {
    request('GET', `${getServiceUrl()}/llm-chat/conversations`, null, callback);
  },

  create(callback) {
    request('POST', `${getServiceUrl()}/llm-chat/conversations`, {}, callback);
  },

  detail(id, callback) {
    request('GET', `${getServiceUrl()}/llm-chat/conversations/${encodeURIComponent(id)}`, null, callback);
  },

  remove(id, callback) {
    request('DELETE', `${getServiceUrl()}/llm-chat/conversations/${encodeURIComponent(id)}`, null, callback);
  },

  clear(id, callback) {
    request('POST', `${getServiceUrl()}/llm-chat/conversations/${encodeURIComponent(id)}/clear`, {}, callback);
  },

  /**
   * 与默认主语言模型多轮对话。
   * 不走自动重试：一次失败再连打会重复消耗模型额度。
   */
  completions(payload, callback) {
    RequestService.sendRequest()
      .url(`${getServiceUrl()}/llm-chat/completions`)
      .method('POST')
      .timeout(CHAT_TIMEOUT_MS)
      .data(payload)
      .success((res) => {
        RequestService.clearRequestTime();
        callback(res);
      })
      .fail((res) => {
        RequestService.clearRequestTime();
        callback(res);
      })
      .networkFail((err) => {
        console.error('大模型对话失败:', err);
        callback(failResult());
      }).send();
  },
};
