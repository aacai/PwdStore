import { KRNativeRenderController, KRRecord, Kuikly } from '@kuikly-open/render';
import globalNativeManager from '../kuikly/MyNativeManager';
import { KuiklyViewDelegate } from '../kuikly/KuiklyViewDelegate';
import { ContextCodeHandler } from '../kuikly/ContextCodeHandler';
import router from '@ohos.router';
import { hilog } from '@kit.PerformanceAnalysisKit';

@Entry
@Component
struct Index {
  private kuiklyViewDelegate = new KuiklyViewDelegate();
  private kuiklyController: KRNativeRenderController | null = null;
  private pageName: string | null = null;
  private pageData?: KRRecord;
  private contextCode: string = '';
  private contextCodeHandler: ContextCodeHandler = new ContextCodeHandler();
  private useDefaultBackPress = true;
  @State showKuikly: boolean = false;

  onBackPress(): boolean | void {
    if (this.useDefaultBackPress) {
      return;
    }
    this.kuiklyController?.sendBackPressEvent();
    return true;
  }

  aboutToAppear(): void {
    const params = router.getParams() as Record<string, Object>;
    this.pageName = params?.pageName as string;
    this.pageData = (params?.pageData as KRRecord | null) ?? {};
    if (this.contextCodeHandler.isNeedGetContextCode(params)) {
      this.contextCodeHandler.handleGetContextCode(
        getContext(),
        params,
        (contextCode) => {
          this.contextCode = contextCode;
          this.showKuikly = true;
        },
        (stack) => {
          this.showExceptionDialog(stack);
        }
      );
    } else {
      this.showKuikly = true;
    }
  }

  build() {
    Stack() {
      if (this.showKuikly) {
        Kuikly({
          pageName: this.pageName ?? 'PasswordBox',
          pageData: this.pageData ?? {},
          delegate: this.kuiklyViewDelegate,
          contextCode: this.contextCode,
          executeMode: this.contextCodeHandler.getExecuteMode(this.contextCode),
          onControllerReadyCallback: (controller) => {
            this.kuiklyController = controller;
            controller.registerExceptionCallback((executeMode, stack) => {
              this.showExceptionDialog(stack);
              const stackInfo: KRRecord = JSON.parse(stack);
              stackInfo['stack'].toString().split('\n').forEach((it) => {
                hilog.error(0x0000, 'PasswordBox', '%{public}s', it);
              });
            });
          },
          nativeManager: globalNativeManager,
        })
      }
    }.expandSafeArea([SafeAreaType.KEYBOARD])
  }

  private showExceptionDialog(stack: string): void {
    hilog.error(0x0000, 'PasswordBox', 'Kuikly exception: %{public}s', stack);
  }

  onPageShow(): void {
    this.kuiklyViewDelegate.pageDidAppear();
  }

  onPageHide(): void {
    this.kuiklyViewDelegate.pageDidDisappear();
  }
}
