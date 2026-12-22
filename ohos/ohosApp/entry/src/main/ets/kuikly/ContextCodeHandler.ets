import { KRRenderExecuteModeBase, KRRenderNativeMode } from '@kuikly-open/render';

export class ContextCodeHandler {
  isNeedGetContextCode(params: Record<string, Object>): boolean {
    return false;
  }

  handleGetContextCode(
    context: Context,
    params: Record<string, Object>,
    callback: (contextCodeParam: string) => void,
    exceptionCallback: (stack: string) => void
  ): void {
    callback('');
  }

  getExecuteMode(contextCode: string): KRRenderExecuteModeBase {
    return KRRenderNativeMode.Native;
  }
}
