import { getServiceUrl } from '../api';
import RequestService from '../httpRequest';

const CHAT_TIMEOUT_MS = 130000;

function failResult(msg) {
  return { data: { code: -1, msg: msg || '' } };
}

export default {
  /**
   * 当前默认主语言模型。失败也回调，避免页面一直停在加载态。
   */
  model(callback) {
    RequestService.sendRequest()
      .url(`${getServiceUrl()}/llm-chat/model`)
      .method('GET')
      .success((res) => {
        RequestService.clearRequestTime();
        callback(res);
      })
      .fail((res) => {
        RequestService.clearRequestTime();
        callback(res);
      })
      .networkFail((err) => {
        console.error('获取默认模型失败:', err);
        callback(failResult());
      }).send();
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
