package zhiqiu.app.kuikly.pages

import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.base.Color
import com.tencent.kuikly.core.base.ViewBuilder
import com.tencent.kuikly.core.pager.Pager
import com.tencent.kuikly.core.views.Text

@Page("PasswordBox")
internal class PasswordBoxPage : Pager() {
    override fun body(): ViewBuilder {
        return {
            attr {
                allCenter()
                backgroundColor(Color(0xFFF7F7F7L))
            }
            Text {
                attr {
                    text("密码盒")
                    fontSize(28f)
                    color(Color(0xFF222222L))
                }
            }
        }
    }
}
