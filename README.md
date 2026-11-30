<h1>梅花易数 - AI 智能解卦助手 (Mei Hua Yi Shu AI)</h1>

一款将传统易经“梅花易数”与现代大语言模型（LLM）完美结合的开源移动端应用。支持时间起卦、数字起卦，并接入 DeepSeek 等 AI 模型，为你提供专业的卦象分析与解答。

<h2>项目简介</h2>

本项目旨在通过现代科技传承与简化传统易学。用户只需输入当前时间或随机的三个数字，系统即可自动推演本卦、互卦、变卦，并计算体用关系与五行生克。同时，创新性地集成了 AI 服务，一键调用大模型进行深度解卦，让晦涩难懂的卦辞变得通俗易懂。

软件初衷： 该软件永久免费，仅供学习与交流使用（作者：谢树鑫）。

<h3>一、核心功能 (Features)</h3>
<ul>
  <li>时间起卦：基于农历、干支、节气精准计算，输入所问之事即可自动起卦。</li><br>
  <li>数字起卦：支持输入三个随机数字进行起卦，提供“随机填充”按钮，方便快捷。</li><br>
  <li>专业排盘：自动生成“本卦、互卦、变卦”三卦，清晰标注“体卦”与“用卦”，并分析五行生克关系（如：体生用，泄气）。</li><br>
  <li>AI 智能解卦：
      <ul>
        <li>内置并推荐小米 MiMo 及 DeepSeek 深度推理模型。</li>
        <li>支持用户自定义配置 API Key。</li>
        <li>提供不同模型选择（如 DeepSeek Flash 快速版 / DeepSeek V4 Pro 深度版），平衡速度与质量。</li>
        <li>一键调用 AI 生成通俗易懂的解卦建议。</li>
      </ul>
  </li><br>
  <li>个性化 UI：
    <ul>
      <li>支持浅色模式、深色模式及跟随系统。</li>
      <li>提供多种背景主题（流光背景、纯色背景、自定义图片）。</li>
    </ul>
  </li>
</ul><br>
<h3>二、界面预览 (Screenshots)</h3>
<table>
        <thead>
            <tr>
                <th align="center">首页</th>
                <th align="center">时间起卦</th>
                <th align="center">数字起卦</th>
                <th align="center">卦象结果</th>
                <th align="center">设置页1</th>
                <th align="center">设置页2</th>
            </tr>
        </thead>
        <tbody>
            <tr>
                <td align="center"><img width="270" height="600" alt="Screenshot_2026-11-30-20-34-20-130_com meihua yi" src="https://github.com/user-attachments/assets/4e795daa-39ed-436a-9d64-f2888b668406" /></td>
                <td align="center"><img width="270" height="600" alt="Screenshot_2026-11-30-20-34-29-410_com meihua yi" src="https://github.com/user-attachments/assets/b3b41007-c107-457b-9eb3-2cebbcc88eac" /></td>
                <td align="center"><img width="270" height="600" alt="Screenshot_2026-11-30-20-34-26-177_com meihua yi" src="https://github.com/user-attachments/assets/139da30a-de2f-4793-850a-101950bc0bd0" /></td>  
                <td align="center"><img width="270" height="600" alt="Screenshot_2026-11-30-20-34-45-725_com meihua yi" src="https://github.com/user-attachments/assets/80b58dc0-a223-4ef3-8159-4c6c4248f5bd" /></td>
                <td align="center"><img width="270" height="600" alt="Screenshot_2026-11-30-20-34-05-013_com meihua yi" src="https://github.com/user-attachments/assets/231ae0b0-2bb5-4b24-9b76-479b324be413" /></td>
                <td align="center"><img width="270" height="600" alt="Screenshot_2026-11-30-20-34-08-242_com meihua yi" src="https://github.com/user-attachments/assets/a9387161-f445-4799-8d1a-ec5ab6f889f2" /></td>
            </tr>
        </tbody>
    </table><br><br>

<h2>技术架构 (Tech Stack)</h2>
<ul>
  <li>js / html / java </li><br>
  <li>本地算法：内置万年历转换、干支计算、梅花易数起卦算法。</li><br>
  <li>AI 接口：支持接入 DeepSeek API 和小米 MiMo API。</li><br>
</ul><br>


<h2>AI 功能配置说明</h2> 
为了使用 AI 解卦功能，您需要在应用内配置自己的 API Key：<br>
<ul>
  <li>前往应用设置页面。</li> <br>
  <li>在“AI 服务选择”中，选择 DeepSeek 或 小米 MiMo。</li> <br>
  <li>输入您在该平台申请的 API Key 并保存。</li><br>
  <li>在卦象结果页点击“调用 DeepSeek 生成解卦信息”即可体验。</li><br>
</ul><br>

<h2>免责声明 (Disclaimer)</h2> 
<ul>
  <li> 本软件永久免费，仅供学习、研究和娱乐使用，请勿用于任何商业用途。</li> <br>
  <li>占卜结果及 AI 生成的解卦内容仅供参考，不构成任何医疗、投资、法律等专业建议。请理性看待，相信科学。</li> <br>
  <li>开发者不对因使用本软件产生的任何直接或间接后果承担责任。</li> <br>
</ul><br>

<h2>关于作者</h2> 
<ul>
  <li> 开发者：谢树鑫</li> <br>
  <li> 联系方式：QQ 853539212</li> <br>
  <li>欢迎提交 Issue 或 Pull Request，共同完善这个项目！</li> <br>
</ul><br>

<h2>开源协议 (License)</h2> 

本项目采用 MIT License 开源协议。🌸 梅花易数 - AI 智能解卦助手 (Mei Hua Yi Shu AI)

一款将传统易经“梅花易数”与现代大语言模型（LLM）完美结合的开源移动端应用。支持时间起卦、数字起卦，并接入 DeepSeek 等 AI 模型，为你提供专业的卦象分析与解答。




