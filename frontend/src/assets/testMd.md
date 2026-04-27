# 交互式教程沙盒

---
00:00:00.000 - 00:00:18.000
>- 这是第一步的 fast-track 内容，可用于快速回看。<-
```code
console.log('meta overlay code')
```
[[00:00:03.000 - 00:00:06.000]] (0.35, 0.25)
---

## 一：markdown 常见功能测试

### 数学公式
内联公式：$E = mc^2$
公式块:
$$
\int_0^1 x^2 dx = \frac{1}{3}
$$

### 表格
| 能力 | 状态 | 说明 |
| --- | --- | --- |
| DSL 解析 | ✅ | 自定义 lexer / parser |
| 动作链接 | ✅ | action://highlight |
| 代码复制 | ✅ | markdown-it-copy-code |

### 分点
1. a
2. b
- c
- d

[高亮第一步](action://highlight?step=1)
[高亮第一步第一段落](action://highlight?step=1&para=1)
[高亮第一步第二段落](action://highlight?step=1&para=2)
[高亮第一步第三段落](action://highlight?step=1&para=3)
[高亮第一步第四段落](action://highlight?step=1&para=4)
[高亮第一步第五段落](action://highlight?step=1&para=5)
[高亮第一步第六段落](action://highlight?step=1&para=6)
[高亮第一步第七段落](action://highlight?step=1&para=7)
[高亮第一步第八段落](action://highlight?step=1&para=8)
[高亮第一步第九段落](action://highlight?step=1&para=9)


---
00:00:18.000 - 00:00:36.000
>- 这是第二步的 fast-track 内容，可用于快速回看。<-
---

## 二: 代码块测试

### 代码

行内代码: `int main()`

代码块(可复制):
```c++
int main() {
    std::cout << "Hello, World!" << std::endl;
    return 0;
}
```
``` javascript
function greet(name) {
    console.log(`Hello, ${name}!`);
}
```
```rust
fn main() {
    println!("Hello, World!");
}
```

[高亮第二步](action://highlight?step=2)
[高亮第二步第一段落](action://highlight?step=2&para=1)
[高亮第二步第二段落](action://highlight?step=2&para=2)
[高亮第二步第三段落](action://highlight?step=2&para=3)
[高亮第二步第四段落](action://highlight?step=2&para=4)
[高亮第二步第五段落](action://highlight?step=2&para=5)
[高亮第二步第六段落](action://highlight?step=2&para=6)
[高亮第二步第七段落](action://highlight?step=2&para=7)
[高亮第二步第八段落](action://highlight?step=2&para=8)
[高亮第二步第九段落](action://highlight?step=2&para=9)
---
00:00:36.000 - 00:00:54.000
>- 这是第三步的 fast-track 内容，可用于快速回看。<-
---

## 三: 文本测试
这是一个普通文本。
这是一个 ==高亮文本==。
这是一个 ~~删除线文本~~。
这是一个 **加粗文本**。
这是一个 *斜体文本*。
这是一个 ***加粗斜体文本***。
> 这是一个引用文本。
> > 这是一个嵌套引用文本。

[高亮第三步](action://highlight?step=3)
[高亮第三步第一段落](action://highlight?step=3&para=1)
[高亮第三步第二段落](action://highlight?step=3&para=2)
[高亮第三步第三段落](action://highlight?step=3&para=3)
[高亮第三步第四段落](action://highlight?step=3&para=4)
[高亮第三步第五段落](action://highlight?step=3&para=5)
[高亮第三步第六段落](action://highlight?step=3&para=6)
[高亮第三步第七段落](action://highlight?step=3&para=7)
[高亮第三步第八段落](action://highlight?step=3&para=8)
[高亮第三步第九段落](action://highlight?step=3&para=9)

---
00:00:54.000 - 00:01:12.000
>- 这是第四步的 fast-track 内容，可用于快速回看。<-
---

## 四: 动作链接和链接
### 图片链接
图片页面链接
![谷歌logo](https://www.google.com/favicon.ico)
### 链接
[Google](https://www.google.com)
[百度](https://www.baidu.com)
### 动作链接
[高亮第一步](action://highlight?step=1)
[高亮第一步第三段落](action://highlight?step=1&para=2)
[高亮第二步](action://highlight?step=2)
[高亮第三步](action://highlight?step=3)
[高亮第四步](action://highlight?step=4)
