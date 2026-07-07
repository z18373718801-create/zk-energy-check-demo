from __future__ import annotations

import json
from pathlib import Path

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.table import WD_CELL_VERTICAL_ALIGNMENT
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor


ROOT = Path("/Users/wangchengkai/软著")
OUT_ROOT = ROOT / "软件著作权申请资料"
DRAFT_DIR = OUT_ROOT / "草稿"
FINAL_DIR = OUT_ROOT / "正式资料"
SOFTWARE_NAME = "振坤AI能效体检系统"
DOCX_PATH = FINAL_DIR / f"{SOFTWARE_NAME}_操作手册.docx"
MD_PATH = DRAFT_DIR / f"{SOFTWARE_NAME}_操作手册_草稿.md"
FORMAT_PATH = DRAFT_DIR / "参考手册格式分析.md"
CHECK_MD_PATH = DRAFT_DIR / "操作手册自检记录.md"
CHECK_JSON_PATH = DRAFT_DIR / "操作手册自检记录.json"


def set_cell_shading(cell, fill: str) -> None:
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = tc_pr.find(qn("w:shd"))
    if shd is None:
        shd = OxmlElement("w:shd")
        tc_pr.append(shd)
    shd.set(qn("w:fill"), fill)


def set_cell_border(cell, color: str = "B7C2CE", size: str = "8") -> None:
    tc = cell._tc
    tc_pr = tc.get_or_add_tcPr()
    borders = tc_pr.first_child_found_in("w:tcBorders")
    if borders is None:
        borders = OxmlElement("w:tcBorders")
        tc_pr.append(borders)
    for edge in ("top", "left", "bottom", "right"):
        tag = "w:" + edge
        element = borders.find(qn(tag))
        if element is None:
            element = OxmlElement(tag)
            borders.append(element)
        element.set(qn("w:val"), "single")
        element.set(qn("w:sz"), size)
        element.set(qn("w:space"), "0")
        element.set(qn("w:color"), color)


def set_paragraph_spacing(paragraph, before=0, after=6, line=1.5) -> None:
    fmt = paragraph.paragraph_format
    fmt.space_before = Pt(before)
    fmt.space_after = Pt(after)
    fmt.line_spacing = line


def set_run_font(run, size=12, bold=False, color: str | None = None) -> None:
    run.font.name = "SimSun"
    run._element.rPr.rFonts.set(qn("w:eastAsia"), "SimSun")
    run.font.size = Pt(size)
    run.bold = bold
    if color:
        run.font.color.rgb = RGBColor.from_string(color)


def configure_styles(doc: Document) -> None:
    normal = doc.styles["Normal"]
    normal.font.name = "SimSun"
    normal._element.rPr.rFonts.set(qn("w:eastAsia"), "SimSun")
    normal.font.size = Pt(12)

    for style_name, size, bold, color in [
        ("Heading 1", 16, True, "000000"),
        ("Heading 2", 14, True, "000000"),
        ("Heading 3", 12.5, True, "000000"),
        ("Caption", 10.5, False, "444444"),
        ("List Paragraph", 12, False, "000000"),
    ]:
        style = doc.styles[style_name]
        style.font.name = "SimSun"
        style._element.rPr.rFonts.set(qn("w:eastAsia"), "SimSun")
        style.font.size = Pt(size)
        style.font.bold = bold
        style.font.color.rgb = RGBColor.from_string(color)


def set_document_sections(doc: Document) -> None:
    section = doc.sections[0]
    section.page_width = Cm(21)
    section.page_height = Cm(29.7)
    section.top_margin = Cm(2.4)
    section.bottom_margin = Cm(2.2)
    section.left_margin = Cm(2.4)
    section.right_margin = Cm(2.4)
    section.header_distance = Cm(1.2)
    section.footer_distance = Cm(1.2)


def add_page_number(paragraph) -> None:
    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    paragraph.add_run("— ")
    run = paragraph.add_run()
    fld_char_begin = OxmlElement("w:fldChar")
    fld_char_begin.set(qn("w:fldCharType"), "begin")
    instr_text = OxmlElement("w:instrText")
    instr_text.set(qn("xml:space"), "preserve")
    instr_text.text = "PAGE"
    fld_char_separate = OxmlElement("w:fldChar")
    fld_char_separate.set(qn("w:fldCharType"), "separate")
    fld_text = OxmlElement("w:t")
    fld_text.text = "1"
    fld_char_end = OxmlElement("w:fldChar")
    fld_char_end.set(qn("w:fldCharType"), "end")
    run._r.extend([fld_char_begin, instr_text, fld_char_separate, fld_text, fld_char_end])
    paragraph.add_run(" —")


manual: list[dict] = [
    {"type": "h1", "text": "第一章 系统概述"},
    {"type": "h2", "text": "1.1 系统简介"},
    {"type": "p", "text": "振坤AI能效体检系统是一套面向企事业单位、园区、建筑和生产企业能耗管理场景的软件系统。系统围绕客户建档、建筑和企业对象管理、设备测点维护、能耗数据导入、数据质量检查、能效分析、综合诊断、异常问题管理、报告生成和节能项目建议等工作，提供统一的页面入口和操作流程。用户通过浏览器登录系统后，可根据角色权限查看对应菜单并完成日常诊断工作。"},
    {"type": "p", "text": "系统中的业务对象主要包括客户、建筑、企业、设备、测点、诊断任务、异常问题、报告和项目建议。客户用于记录服务或合同主体；建筑用于记录办公楼、医院、学校、园区楼宇等空间对象；企业用于记录生产经营或工厂对象。设备和测点用于建立能源采集边界，支撑后续用电、用水、用气数据导入和分析。"},
    {"type": "p", "text": "能耗数据进入系统后，系统按照测点编码、数据时间、数据值、单位、能源类型和数据粒度进行基础校验，并结合项目对象信息和设备测点关系形成趋势图表、数据质量评价、能效评分和诊断结果。用户可以在首页概览查看总体数据，在能效分析中查看单个建筑或企业的用能趋势，在综合诊断中创建诊断任务并生成异常问题和报告。"},
    {"type": "h2", "text": "1.2 用户权限"},
    {"type": "p", "text": "系统按照业务职责划分为系统管理员、项目经理和能效工程师三类角色。不同角色登录后，系统左侧菜单和页面入口会根据权限自动调整，用户只能进入本角色允许访问的页面。若用户尝试切换到无权限页面，系统会返回到该角色第一个可见页面。"},
    {"type": "p", "text": "系统管理员拥有全部页面权限，可查看首页概览、项目管理、数据采集、诊断分析、报告项目和系统配置，并可维护用户、角色、权限、字典、诊断规则和碳排因子等基础配置。系统管理员主要负责系统基础数据、账号权限和配置项维护。"},
    {"type": "p", "text": "项目经理可查看首页概览、项目管理、能效分析、异常问题清单、报告中心和项目建议。项目经理主要关注客户、建筑、企业档案及项目转化情况，不直接执行数据采集和综合诊断任务，也不能进入系统配置页面。"},
    {"type": "p", "text": "能效工程师可查看首页概览、数据采集、能效分析、综合诊断、异常问题清单和报告中心。能效工程师主要负责设备测点维护、能耗数据导入、数据质量检查、诊断任务执行、异常问题复核和报告生成，不维护项目建议和系统配置。"},
    {"type": "h1", "text": "第二章 系统运行环境"},
    {"type": "h2", "text": "2.1 系统硬件环境"},
    {"type": "p", "text": "本系统采用浏览器访问方式，用户端无需安装专用客户端。用户使用具备网络连接能力的办公电脑，在浏览器地址栏输入系统访问地址后即可进入登录页面。为保证列表、图表和报告内容完整展示，用户端显示分辨率建议不低于1280×768，推荐使用1920×1080及以上分辨率。"},
    {"type": "p", "text": "系统使用过程中，用户应保持网络连接稳定。若页面长时间无法打开、图表加载失败或数据提交无响应，用户应先检查本机网络状态，并确认当前电脑可以访问系统部署地址。"},
    {"type": "h2", "text": "2.2 系统软件环境"},
    {"type": "p", "text": "用户端建议使用Chrome、Edge、Safari等现代浏览器访问系统，并保持浏览器版本较新。浏览器需要开启JavaScript支持，以保证菜单切换、表格筛选、弹窗编辑、图表展示、文件上传、报告打印等功能正常使用。"},
    {"type": "p", "text": "系统后端运行在Java环境中，当前演示部署使用Java 11和Spring Boot服务，默认服务地址为http://127.0.0.1:8080；前端使用浏览器访问，当前演示地址为http://127.0.0.1:5173。实际部署时，系统访问地址以实施人员提供的内网地址或服务器地址为准。"},
    {"type": "h1", "text": "第三章 登录、注册与退出系统"},
    {"type": "h2", "text": "3.1 登录系统"},
    {"type": "p", "text": "用户打开浏览器并输入系统访问地址后，系统进入登录页面。登录页面显示系统名称、用户名输入框、密码输入框和【登录】按钮。用户需要使用管理员或已分配角色的账号登录系统。"},
    {"type": "steps", "items": ["在【用户名】输入框中输入本人账号。", "在【密码】输入框中输入账号对应密码。", "确认用户名和密码填写无误后，点击【登录】按钮。", "登录成功后，系统进入首页概览，并根据用户角色显示对应菜单。"]},
    {"type": "figure", "caption": "图3.1 登录页面", "placeholder": "请在此处插入“振坤AI能效体检系统登录页面”截图。"},
    {"type": "p", "text": "登录成功后，系统右上角显示当前用户姓名和角色。系统管理员、项目经理和能效工程师登录后看到的菜单不同。系统管理员可查看全部菜单；项目经理主要查看项目管理、能效分析、异常问题、报告和项目建议；能效工程师主要查看数据采集、能效分析、综合诊断、异常问题和报告中心。"},
    {"type": "h2", "text": "3.2 注册账号"},
    {"type": "p", "text": "系统登录页面提供注册入口。用户需要创建演示账号时，可点击登录卡片中的【注册账号】按钮，进入注册表单。注册页面用于录入姓名、用户名、密码、确认密码、角色、手机号和邮箱等信息。"},
    {"type": "steps", "items": ["在登录页面点击【注册账号】按钮。", "在【姓名】输入框中填写使用人姓名。", "在【用户名】输入框中填写登录账号。", "在【密码】和【确认密码】输入框中填写一致的密码。", "在【角色】下拉框中选择系统管理员、项目经理或能效工程师。", "根据需要填写手机号和邮箱。", "点击【注册并进入系统】按钮。", "系统校验通过后，保存账号信息并自动进入系统。"]},
    {"type": "figure", "caption": "图3.2 注册页面", "placeholder": "请在此处插入“注册账号页面”截图。"},
    {"type": "p", "text": "注册时，用户名不能为空且不能与现有用户重复；密码和确认密码必须一致。注册成功后，系统会按照所选角色返回对应菜单。若注册用户选择项目经理角色，则系统默认显示首页概览、项目管理、能效分析、异常问题清单、报告中心和项目建议等页面。"},
    {"type": "h2", "text": "3.3 退出系统"},
    {"type": "p", "text": "用户完成系统使用后，应通过页面右上角的【退出】按钮退出当前账号。退出后，系统清除当前登录状态并返回登录页面。"},
    {"type": "steps", "items": ["在系统任意已登录页面右上角找到当前用户信息。", "点击用户信息右侧的【退出】按钮。", "系统结束当前账号登录状态。", "页面返回登录状态后，退出操作完成。"]},
    {"type": "figure", "caption": "图3.3 退出按钮", "placeholder": "请在此处插入“右上角退出按钮”截图。"},
    {"type": "h1", "text": "第四章 项目经理操作指南"},
    {"type": "p", "text": "项目经理登录系统后，主要负责查看项目整体情况、维护客户及项目对象信息、查看能效分析结果、跟踪异常问题、查看诊断报告和推进项目建议。项目经理不直接维护设备测点，不执行综合诊断任务，也不进入系统配置页面。"},
    {"type": "h2", "text": "4.1 查看首页概览"},
    {"type": "p", "text": "首页概览用于展示当前系统业务数据的总体情况。项目经理进入系统后，可以在首页查看客户数量、建筑数量、企业数量、设备和测点数量、周期用电量、周期用水量、周期用气量、碳排估算、诊断任务数量、未处理异常数量以及报告和项目建议数量。"},
    {"type": "p", "text": "首页还展示近30日用电、用水、用气趋势，能源结构，建筑能耗TOP10，企业能耗TOP10，异常类型与诊断等级分布，诊断任务与项目状态，重点风险对象，数据质量分布和近期诊断报告。项目经理可通过首页快速判断当前服务对象数量、风险对象集中情况和项目转化进度。"},
    {"type": "steps", "items": ["使用项目经理账号登录系统。", "进入首页概览后，查看页面上方统计卡片。", "查看近30日用电、用水、用气趋势，判断是否存在明显波动。", "查看重点风险对象和近期诊断报告，确定需要跟进的客户或对象。", "如需进一步查看某一对象，可通过左侧菜单进入项目管理或能效分析页面。"]},
    {"type": "figure", "caption": "图4.1 首页概览", "placeholder": "请在此处插入“首页概览页面”截图。"},
    {"type": "h2", "text": "4.2 项目管理"},
    {"type": "p", "text": "项目管理用于维护客户、建筑和企业三类对象。客户代表服务或合同主体，建筑代表楼宇、园区建筑、医院、学校、办公楼等空间对象，企业代表生产经营或工厂对象。项目经理通过项目管理模块建立服务边界，为后续能效分析、报告和项目建议提供基础对象信息。"},
    {"type": "h2", "text": "4.2.1 客户管理"},
    {"type": "p", "text": "客户管理页面用于查看和维护客户档案。页面列表展示客户名称、客户类型、地区、联系人、服务阶段和合作模式等信息。项目经理可以通过关键字筛选客户，也可以新增、编辑或删除客户记录。"},
    {"type": "steps", "items": ["在左侧菜单点击【项目管理】，展开二级菜单。", "点击【客户管理】进入客户列表页面。", "在搜索框输入客户名称、联系人或地区关键字筛选记录。", "点击【新增客户】按钮，填写客户名称、客户类型、地区、联系人、联系电话、服务阶段、合作模式和备注。", "确认信息无误后点击【保存】，系统保存记录并返回客户列表。", "如需修改已有客户，点击对应行右侧【编辑】按钮，修改后保存。"]},
    {"type": "figure", "caption": "图4.2 客户管理页面", "placeholder": "请在此处插入“客户管理列表或新增客户窗口”截图。"},
    {"type": "h2", "text": "4.2.2 建筑管理"},
    {"type": "p", "text": "建筑管理页面用于维护建筑对象。页面展示建筑名称、所属客户ID、建筑类型、建筑面积、开放时间和空调类型等信息。建筑对象通常用于办公楼、商业综合体、学校、医院、机关和园区建筑等能效诊断场景。"},
    {"type": "steps", "items": ["在左侧菜单进入【项目管理】下的【建筑管理】页面。", "查看建筑列表中的建筑名称、所属客户、类型、面积和开放时间。", "点击【新增建筑】按钮。", "填写所属客户ID、建筑名称、建筑类型、建筑面积、楼层数、使用人数、开放时间、空调类型和照明类型。", "点击【保存】后，系统将建筑对象加入列表。", "如需维护建筑信息，点击对应行【编辑】按钮进行修改。"]},
    {"type": "h2", "text": "4.2.3 企业管理"},
    {"type": "p", "text": "企业管理页面用于维护生产经营或工厂对象。页面展示企业名称、所属客户ID、行业、主要产品、年产值和重点设备等信息。企业对象常用于制造业、食品加工、印染、电子、冷链物流等能效诊断场景。"},
    {"type": "steps", "items": ["进入【项目管理】下的【企业管理】页面。", "查看企业列表中的行业、产品、年产值和重点设备等信息。", "点击【新增企业】按钮。", "填写所属客户ID、企业名称、行业类别、主要产品、年产值、年产量、建筑面积、员工人数和重点设备。", "点击【保存】后，系统保存企业对象。", "项目经理可根据企业信息判断后续适合开展的诊断和项目建议方向。"]},
    {"type": "figure", "caption": "图4.3 建筑管理和企业管理页面", "placeholder": "请在此处插入“建筑管理或企业管理页面”截图。"},
    {"type": "h2", "text": "4.3 查看能效分析"},
    {"type": "p", "text": "能效分析页面用于查看单个建筑或企业的能耗趋势、评分、等级、强度指标、碳排估算、数据质量、夜间用电占比和周末用电比等信息。项目经理通过该页面了解对象当前能效水平，为后续沟通报告和项目建议提供依据。"},
    {"type": "steps", "items": ["在左侧菜单点击【诊断分析】下的【能效分析】。", "在对象下拉框中选择需要查看的建筑或企业。", "在能源类型下拉框中选择【电】【水】【气】或【综合】。", "点击【查看能效分析】按钮。", "查看页面上方评分卡片，包括能效评分、等级、强度指标、碳排估算、当前口径总量和数据质量。", "查看日趋势、月趋势、用电趋势、用水趋势、用气趋势和能源构成。", "阅读页面下方分析结论，判断是否需要安排能效工程师进一步诊断。"]},
    {"type": "figure", "caption": "图4.4 能效分析页面", "placeholder": "请在此处插入“能效分析页面”截图。"},
    {"type": "h2", "text": "4.4 查看异常问题清单"},
    {"type": "p", "text": "异常问题清单用于展示诊断任务产生的异常风险。项目经理可以查看问题编号、对象、类型、规则名称、等级、判断依据、建议措施和处理状态。项目经理主要通过该页面了解问题严重程度和处理进度。"},
    {"type": "steps", "items": ["在左侧菜单点击【诊断分析】下的【异常问题清单】。", "查看列表中的对象名称、异常类型和问题等级。", "阅读判断依据，了解系统识别问题的原因。", "阅读建议措施，判断是否需要形成项目建议或沟通计划。", "根据实际跟进情况，在状态下拉框中选择【未处理】【已确认】【已忽略】或【已关闭】。", "状态调整后，系统保存当前问题处理状态。"]},
    {"type": "figure", "caption": "图4.5 异常问题清单页面", "placeholder": "请在此处插入“异常问题清单页面”截图。"},
    {"type": "h2", "text": "4.5 查看报告中心"},
    {"type": "p", "text": "报告中心用于查看已生成的诊断报告。项目经理可以选择报告，查看报告类型、客户名称、报告日期、诊断对象说明、数据质量评价、异常问题清单、节能项目建议和综合结论。"},
    {"type": "steps", "items": ["在左侧菜单点击【报告项目】下的【报告中心】。", "在报告下拉框中选择需要查看的报告。", "查看报告基本信息，包括报告类型、客户名称和报告日期。", "依次阅读诊断对象说明、数据质量评价、异常问题清单、节能项目建议和综合结论。", "如需留档或提交给客户，点击【导出PDF/打印】按钮，通过浏览器打印功能导出PDF。"]},
    {"type": "figure", "caption": "图4.6 报告中心页面", "placeholder": "请在此处插入“报告中心页面”截图。"},
    {"type": "h2", "text": "4.6 跟进项目建议"},
    {"type": "p", "text": "项目建议页面用于跟踪由诊断结果转化出的节能项目线索。列表展示项目名称、对象、类型、措施、投资、潜力、优先级、合作方、转化模式和状态。项目经理通过该页面记录项目沟通和转化进度。"},
    {"type": "steps", "items": ["在左侧菜单点击【报告项目】下的【项目建议】。", "查看项目建议列表中的项目名称、对象、投资和节能潜力。", "结合优先级判断需要优先沟通的项目。", "根据项目推进情况，在状态下拉框中选择【待沟通】【已沟通】【方案中】【已转化】或【暂缓】。", "系统保存项目建议状态，供后续首页项目状态统计使用。"]},
    {"type": "figure", "caption": "图4.7 项目建议页面", "placeholder": "请在此处插入“项目建议页面”截图。"},
    {"type": "h1", "text": "第五章 能效工程师操作指南"},
    {"type": "p", "text": "能效工程师登录系统后，主要负责数据采集、数据质量检查、能效分析、综合诊断、异常问题查看和报告生成。能效工程师不维护项目建议，不进入系统配置页面。"},
    {"type": "h2", "text": "5.1 设备台账"},
    {"type": "p", "text": "设备台账用于记录系统采集或导入数据所关联的计量设备。页面展示设备名称、设备编号、设备类型、对象类型、对象ID、安装位置、通讯方式和在线状态等信息。能效工程师应先确认设备与建筑或企业对象的对应关系，再进行测点管理和数据导入。"},
    {"type": "steps", "items": ["在左侧菜单点击【数据采集】下的【设备台账】。", "查看设备列表中的设备编号、对象类型、对象ID和在线状态。", "如需新增设备，点击【新增设备】按钮。", "填写设备名称、设备编号、设备类型、所属对象类型、所属对象ID、安装位置、通讯方式和状态。", "点击【保存】后，系统保存设备台账。", "如设备所属对象发生变化，点击【编辑】按钮修改对象类型或对象ID。"]},
    {"type": "figure", "caption": "图5.1 设备台账页面", "placeholder": "请在此处插入“设备台账页面”截图。"},
    {"type": "h2", "text": "5.2 测点管理"},
    {"type": "p", "text": "测点管理用于维护能耗数据的采集点。测点通常与设备关联，并记录测点编码、数据类型、单位和能源类型。系统导入数据时，会根据测点编码判断数据是否可以匹配到已登记测点。"},
    {"type": "steps", "items": ["在左侧菜单点击【数据采集】下的【测点管理】。", "查看测点列表中的测点名称、测点编码、设备ID、单位和能源类型。", "点击【新增测点】按钮。", "填写测点名称、测点编码、设备ID、数据类型、单位和能源类型。", "点击【保存】后，系统保存测点信息。", "数据导入前，应确认CSV或Excel中的测点编码已经在测点列表中存在。"]},
    {"type": "h2", "text": "5.3 数据导入"},
    {"type": "p", "text": "数据导入页面用于导入用电、用水和用气等能耗数据。页面支持直接粘贴CSV内容，也支持上传Excel、CSV文件。导入字段包括测点编码、数据时间、数据值、单位、能源类型和数据粒度。"},
    {"type": "steps", "items": ["在左侧菜单点击【数据采集】下的【数据导入】。", "查看页面提示的字段格式。", "如需使用模板，点击【下载模板】按钮获取示例文件。", "在文本框中粘贴CSV数据，或点击【上传Excel/CSV】选择本地文件。", "点击【导入数据】按钮。", "系统完成导入后，在页面显示成功条数和错误条数。", "如存在错误，查看页面下方错误提示，根据测点编码、负值记录或字段格式问题修正数据后重新导入。"]},
    {"type": "figure", "caption": "图5.2 数据导入页面", "placeholder": "请在此处插入“数据导入页面”截图。"},
    {"type": "h2", "text": "5.4 数据质量检查"},
    {"type": "p", "text": "数据质量检查页面用于查看建筑和企业对象的数据完整性情况。页面展示对象名称、对象类型、分类、等级、评分、测点数、数据记录、完整率、重复记录和负值记录。能效工程师应在运行综合诊断前查看数据质量，避免使用明显缺失或异常的数据生成诊断结论。"},
    {"type": "steps", "items": ["在左侧菜单点击【数据采集】下的【数据质量检查】。", "查看各对象的数据质量等级和评分。", "查看完整率，判断当前对象数据是否覆盖诊断周期。", "查看重复记录和负值记录，确认是否存在明显采集或导入问题。", "对于数据质量较低的对象，应先补充或修正数据，再进行综合诊断。"]},
    {"type": "figure", "caption": "图5.3 数据质量检查页面", "placeholder": "请在此处插入“数据质量检查页面”截图。"},
    {"type": "h2", "text": "5.5 能效分析"},
    {"type": "p", "text": "能效工程师使用能效分析页面时，除查看项目经理关注的评分和趋势外，还应重点关注夜间用电占比、周末用电比、数据质量等级、单位面积电耗或单位产值电耗等指标。这些指标可作为后续综合诊断和异常判断的依据。"},
    {"type": "steps", "items": ["进入【诊断分析】下的【能效分析】页面。", "选择建筑或企业对象。", "选择能源类型并点击【查看能效分析】。", "查看日趋势和月趋势，判断是否存在周期性波动或突增。", "查看夜间用电占比和周末用电比，判断是否存在非工作时段基荷偏高。", "查看能源构成和碳排估算，为诊断报告中的对象说明准备数据。"]},
    {"type": "h2", "text": "5.6 综合诊断"},
    {"type": "p", "text": "综合诊断页面用于创建并运行诊断任务。能效工程师可以选择建筑或企业对象，设置诊断周期和报告类型，点击按钮后系统创建任务并执行诊断，生成异常问题和项目建议。"},
    {"type": "steps", "items": ["在左侧菜单点击【诊断分析】下的【综合诊断】。", "在任务名称输入框中填写诊断任务名称，例如“2026年4月综合诊断”。", "在对象下拉框中选择需要诊断的建筑或企业。", "在报告类型下拉框中选择建筑诊断报告、企业诊断报告或月度能源简报。", "在日期选择框中选择诊断起止日期。", "点击【创建并运行诊断】按钮。", "系统运行完成后，在页面展示诊断结果表，包含规则编号、规则名称、等级、判断依据和建议措施。", "下方诊断任务列表同步更新任务状态、评分和等级。"]},
    {"type": "figure", "caption": "图5.4 综合诊断页面", "placeholder": "请在此处插入“综合诊断页面”截图。"},
    {"type": "p", "text": "综合诊断当前覆盖夜间用电异常、周末用电异常、当日用电突增、夜间最小流量异常、单位面积电耗偏高、夜间基荷偏高和单位产值能耗偏高等规则。系统根据对象数据和规则阈值生成异常问题，能效工程师应结合现场情况复核判断依据。"},
    {"type": "h2", "text": "5.7 生成报告"},
    {"type": "p", "text": "诊断任务生成后，能效工程师可以在综合诊断页面的任务列表中点击【生成报告】。系统根据任务、能效评分、数据质量、异常问题和项目建议生成报告，并自动切换到报告中心页面。"},
    {"type": "steps", "items": ["在综合诊断页面查看诊断任务列表。", "找到需要出具报告的任务。", "确认报告类型选择正确。", "点击该任务右侧【生成报告】按钮。", "系统生成报告后进入报告中心。", "在报告中心查看报告内容，如需归档可点击【导出PDF/打印】。"]},
    {"type": "h2", "text": "5.8 处理异常问题"},
    {"type": "p", "text": "能效工程师可在异常问题清单中查看综合诊断生成的问题，并根据复核结果调整问题状态。对于确认存在的异常，应保留为已确认状态；对于明显由数据缺失、测点误配或特殊运营安排造成的异常，可在核实后调整为已忽略或已关闭。"},
    {"type": "steps", "items": ["进入【异常问题清单】页面。", "查看问题编号、对象、类型、规则名称和等级。", "结合判断依据核对能耗数据和对象运行情况。", "查看建议措施，判断是否需要补充现场核查。", "在状态下拉框中更新处理状态。", "状态保存后，问题记录可继续用于报告和首页风险统计。"]},
    {"type": "h1", "text": "第六章 系统管理员操作指南"},
    {"type": "p", "text": "系统管理员负责系统基础配置和账号权限维护。系统管理员登录后可访问全部页面，包括系统配置、系统管理和各业务模块。管理员进行配置修改时，应结合实际管理要求谨慎操作，避免影响用户菜单、诊断规则和报告数据。"},
    {"type": "h2", "text": "6.1 诊断规则配置"},
    {"type": "p", "text": "诊断规则配置页面用于维护诊断规则和碳排因子。页面左侧为诊断规则列表，展示规则编号、规则名称、类型、阈值和等级；页面右侧为碳排因子列表，展示能源类型、单位、因子和因子单位。"},
    {"type": "steps", "items": ["使用系统管理员账号登录系统。", "在左侧菜单点击【系统配置】下的【诊断规则配置】。", "查看诊断规则列表中的规则编号、名称、类型、阈值和等级。", "如需新增规则，点击【新增诊断规则】按钮，填写编号、规则名称、类型、阈值和等级后保存。", "如需修改规则阈值，点击对应行【编辑】按钮，修改后点击【保存】。", "查看碳排因子列表，确认电、水、气等能源类型对应单位和换算因子。", "如需维护碳排因子，点击新增或编辑按钮，填写能源类型、单位、因子和因子单位后保存。"]},
    {"type": "figure", "caption": "图6.1 诊断规则配置页面", "placeholder": "请在此处插入“诊断规则配置页面”截图。"},
    {"type": "p", "text": "诊断规则和碳排因子会影响后续诊断结果、碳排估算和报告内容。管理员修改规则或因子前，应确认调整依据，并在修改后使用典型对象进行验证。"},
    {"type": "h2", "text": "6.2 用户管理"},
    {"type": "p", "text": "用户管理页面用于管理员查看、创建和维护系统用户账号。页面展示用户名、姓名、电话、邮箱、角色和状态。管理员可以新增用户、编辑用户信息或删除用户。"},
    {"type": "steps", "items": ["在左侧菜单点击【系统配置】下的【系统管理】。", "进入系统管理页面后，默认打开【用户管理】页签。", "查看用户列表中的用户名、姓名、联系方式、角色和状态。", "点击【新增用户】按钮，填写用户名、姓名、电话、邮箱、角色和状态。", "点击【保存】后，系统将用户加入列表。", "如需修改用户信息，点击对应行【编辑】按钮。", "如需删除无效用户，点击对应行【删除】按钮。"]},
    {"type": "figure", "caption": "图6.2 用户管理页面", "placeholder": "请在此处插入“用户管理页面”截图。"},
    {"type": "p", "text": "系统当前只保留系统管理员、项目经理和能效工程师三类角色。管理员新增或编辑用户时，应按照用户实际岗位选择角色，避免为普通项目人员分配系统管理员权限。"},
    {"type": "h2", "text": "6.3 角色管理"},
    {"type": "p", "text": "角色管理页面用于查看系统内置角色信息。页面展示角色名称、角色代码、权限数量、状态和说明。当前系统的角色范围为系统管理员、项目经理和能效工程师。"},
    {"type": "steps", "items": ["进入【系统管理】页面。", "点击【角色管理】页签。", "查看角色名称、角色代码、权限数量、状态和说明。", "如需调整角色说明或状态，点击对应行【编辑】按钮。", "确认修改内容无误后点击【保存】。"]},
    {"type": "h2", "text": "6.4 权限管理"},
    {"type": "p", "text": "权限管理页面用于查看系统菜单和功能权限。页面展示菜单名称、权限代码、路由路径和类型。权限与前端菜单和后端登录返回菜单共同控制用户可见页面。"},
    {"type": "steps", "items": ["进入【系统管理】页面。", "点击【权限管理】页签。", "查看权限列表中的菜单名称、权限代码、路由路径和类型。", "核对首页概览、项目管理、数据采集、诊断分析、报告项目和系统配置等菜单权限是否完整。", "如需维护权限信息，点击新增或编辑按钮修改记录。"]},
    {"type": "figure", "caption": "图6.3 角色管理和权限管理页面", "placeholder": "请在此处插入“角色管理或权限管理页面”截图。"},
    {"type": "h2", "text": "6.5 数据字典维护"},
    {"type": "p", "text": "数据字典用于维护系统中常用分类和选项。管理员可以在数据字典页签查看字典分类、字典名称、字典值和状态，并根据业务需要新增、编辑或删除字典记录。"},
    {"type": "steps", "items": ["进入【系统管理】页面。", "点击【数据字典】页签。", "查看现有字典分类、名称、值和状态。", "点击【新增字典】按钮，填写字典分类、字典名称、字典值和状态。", "点击【保存】后，系统保存字典记录。"]},
    {"type": "h2", "text": "6.6 全量业务数据维护"},
    {"type": "p", "text": "系统管理员可访问项目经理和能效工程师的全部业务页面，因此也可以维护客户、建筑、企业、设备、测点、诊断任务、异常问题、报告和项目建议等数据。管理员通常只在数据初始化、演示准备、权限核查或数据异常时直接修改业务记录。"},
    {"type": "steps", "items": ["根据需要进入对应业务页面。", "使用页面上方筛选框查找目标记录。", "点击新增、编辑或删除按钮维护数据。", "修改完成后返回首页概览，检查统计数据是否同步变化。", "如涉及诊断规则、碳排因子或权限调整，应再次使用对应角色账号登录验证菜单和功能是否符合预期。"]},
]


manual.extend([
    {"type": "h1", "text": "第七章 使用注意事项"},
    {"type": "h2", "text": "7.1 数据维护注意事项"},
    {"type": "p", "text": "系统当前使用演示数据，适合项目演示、软著截图和流程说明。用户新增、修改或删除记录后，可以在当前运行期间查看变化；后端服务重启后，数据会恢复为内置演示数据。正式部署时，应根据实施方案接入数据库或持久化存储。"},
    {"type": "p", "text": "导入能耗数据前，应先确认设备和测点已经建立，并且导入文件中的测点编码与系统测点编码一致。若导入后出现错误提示，应根据提示检查字段数量、数据值、负值记录和测点编码。"},
    {"type": "h2", "text": "7.2 权限使用注意事项"},
    {"type": "p", "text": "用户应使用与本人职责对应的账号登录系统。项目经理账号主要用于查看项目、报告和项目建议；能效工程师账号主要用于数据采集和综合诊断；系统管理员账号用于系统配置和权限维护。管理员不应将系统管理员权限分配给无需维护系统配置的人员。"},
    {"type": "h2", "text": "7.3 报告使用注意事项"},
    {"type": "p", "text": "报告中心生成的报告用于展示诊断对象说明、数据质量评价、异常问题、项目建议和综合结论。用户导出PDF或打印报告前，应先检查诊断对象、报告类型、异常问题和项目建议是否符合实际业务情况。对于用于正式提交的报告，建议结合现场核查结果进行人工复核。"},
])


toc_items = [
    ("第一章 系统概述", "1"),
    ("1.1 系统简介", "1"),
    ("1.2 用户权限", "2"),
    ("第二章 系统运行环境", "3"),
    ("2.1 系统硬件环境", "3"),
    ("2.2 系统软件环境", "3"),
    ("第三章 登录、注册与退出系统", "4"),
    ("3.1 登录系统", "4"),
    ("3.2 注册账号", "5"),
    ("3.3 退出系统", "6"),
    ("第四章 项目经理操作指南", "7"),
    ("4.1 查看首页概览", "7"),
    ("4.2 项目管理", "8"),
    ("4.3 查看能效分析", "11"),
    ("4.4 查看异常问题清单", "12"),
    ("4.5 查看报告中心", "13"),
    ("4.6 跟进项目建议", "14"),
    ("第五章 能效工程师操作指南", "15"),
    ("5.1 设备台账", "15"),
    ("5.2 测点管理", "16"),
    ("5.3 数据导入", "17"),
    ("5.4 数据质量检查", "18"),
    ("5.5 能效分析", "19"),
    ("5.6 综合诊断", "20"),
    ("5.7 生成报告", "21"),
    ("5.8 处理异常问题", "22"),
    ("第六章 系统管理员操作指南", "23"),
    ("6.1 诊断规则配置", "23"),
    ("6.2 用户管理", "24"),
    ("6.3 角色管理", "25"),
    ("6.4 权限管理", "26"),
    ("6.5 数据字典维护", "27"),
    ("6.6 全量业务数据维护", "27"),
    ("第七章 使用注意事项", "28"),
]


def add_cover(doc: Document) -> None:
    for _ in range(4):
        doc.add_paragraph()
    title = doc.add_paragraph()
    title.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = title.add_run("振坤AI能效体检系统")
    set_run_font(r, 26, True)
    version = doc.add_paragraph()
    version.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = version.add_run("V1.0")
    set_run_font(r, 24, True)
    for _ in range(2):
        doc.add_paragraph()
    for char in "操作手册":
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        r = p.add_run(char)
        set_run_font(r, 28, True)
    for _ in range(6):
        doc.add_paragraph()
    date = doc.add_paragraph()
    date.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = date.add_run("二〇二六年五月")
    set_run_font(r, 14)
    doc.add_page_break()


def add_toc(doc: Document) -> None:
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run("目录")
    set_run_font(r, 18, True)
    p.paragraph_format.space_after = Pt(18)
    for title, page in toc_items:
        p = doc.add_paragraph()
        p.paragraph_format.left_indent = Cm(0.6 if title[0].isdigit() else 0)
        p.paragraph_format.space_after = Pt(3)
        p.paragraph_format.tab_stops.add_tab_stop(Cm(15.2))
        run = p.add_run(title)
        set_run_font(run, 11.5)
        run = p.add_run("\t" + page)
        set_run_font(run, 11.5)
    doc.add_page_break()


def add_header_footer(doc: Document) -> None:
    section = doc.sections[0]
    header = section.header.paragraphs[0]
    header.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = header.add_run(SOFTWARE_NAME + " 操作手册")
    set_run_font(r, 9)
    footer = section.footer.paragraphs[0]
    add_page_number(footer)


def add_heading(doc: Document, text: str, level: int) -> None:
    p = doc.add_heading(text, level=level)
    p.alignment = WD_ALIGN_PARAGRAPH.LEFT
    p.paragraph_format.space_before = Pt(12 if level == 1 else 8)
    p.paragraph_format.space_after = Pt(8 if level == 1 else 6)
    for run in p.runs:
        set_run_font(run, 16 if level == 1 else (14 if level == 2 else 12.5), True)


def add_body_paragraph(doc: Document, text: str) -> None:
    p = doc.add_paragraph()
    p.paragraph_format.first_line_indent = Cm(0.74)
    set_paragraph_spacing(p, after=6, line=1.5)
    run = p.add_run(text)
    set_run_font(run, 12)


def add_steps(doc: Document, items: list[str]) -> None:
    intro = doc.add_paragraph()
    intro.paragraph_format.first_line_indent = Cm(0.74)
    set_paragraph_spacing(intro, after=4, line=1.5)
    r = intro.add_run("用户进行该项操作时，可按以下步骤操作：")
    set_run_font(r, 12)
    for idx, item in enumerate(items, start=1):
        p = doc.add_paragraph(style="List Paragraph")
        p.paragraph_format.left_indent = Cm(1.0)
        p.paragraph_format.first_line_indent = Cm(-0.3)
        set_paragraph_spacing(p, after=3, line=1.4)
        r = p.add_run(f"({idx}) {item}")
        set_run_font(r, 12)


def add_figure_placeholder(doc: Document, caption: str, placeholder: str) -> None:
    table = doc.add_table(rows=1, cols=1)
    table.autofit = False
    cell = table.cell(0, 0)
    cell.width = Cm(15.2)
    cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
    set_cell_shading(cell, "F2F4F7")
    set_cell_border(cell)
    p = cell.paragraphs[0]
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(36)
    p.paragraph_format.space_after = Pt(36)
    r = p.add_run("【截图预留】\n" + placeholder)
    set_run_font(r, 11, False, "667085")
    cap = doc.add_paragraph(style="Caption")
    cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
    set_paragraph_spacing(cap, after=8, line=1.2)
    r = cap.add_run(caption)
    set_run_font(r, 10.5)


def add_manual_body(doc: Document) -> None:
    for item in manual:
        item_type = item["type"]
        if item_type == "h1":
            add_heading(doc, item["text"], 1)
        elif item_type == "h2":
            add_heading(doc, item["text"], 2)
        elif item_type == "h3":
            add_heading(doc, item["text"], 3)
        elif item_type == "p":
            add_body_paragraph(doc, item["text"])
        elif item_type == "steps":
            add_steps(doc, item["items"])
        elif item_type == "figure":
            add_figure_placeholder(doc, item["caption"], item["placeholder"])


def write_markdown() -> None:
    lines = [f"# {SOFTWARE_NAME} 操作手册", ""]
    for item in manual:
        item_type = item["type"]
        if item_type == "h1":
            lines.extend([f"## {item['text']}", ""])
        elif item_type == "h2":
            lines.extend([f"### {item['text']}", ""])
        elif item_type == "h3":
            lines.extend([f"#### {item['text']}", ""])
        elif item_type == "p":
            lines.extend([item["text"], ""])
        elif item_type == "steps":
            lines.append("用户进行该项操作时，可按以下步骤操作：")
            for idx, step in enumerate(item["items"], start=1):
                lines.append(f"{idx}. {step}")
            lines.append("")
        elif item_type == "figure":
            lines.extend([f"【截图预留：{item['placeholder']}】", "", item["caption"], ""])
    MD_PATH.write_text("\n".join(lines), encoding="utf-8")


def write_format_analysis() -> None:
    FORMAT_PATH.write_text(
        "\n".join([
            "# 参考手册格式分析",
            "",
            "参考文件：/Users/wangchengkai/软著/NOTAM智能解析系统V2.0_操作手册_0521_wck.docx",
            "",
            "## 版式特征",
            "",
            "- 采用封面、目录、正文的软著操作手册结构。",
            "- 封面顶部为软件名称和版本号，中部竖向排列“操作手册”。",
            "- 正文以“第一章、第二章”划分一级章节，以“1.1、1.2”划分二级章节，必要时使用三级标题。",
            "- 目录列出一级、二级和部分三级标题，右侧标注页码。",
            "- 正文基本不使用表格，主要采用段落、步骤列表和截图图注组织内容。",
            "- 图注采用“图3.1 登录页面”一类编号方式，截图放在对应操作说明之后。",
            "",
            "## 叙述视角",
            "",
            "- 采用第三人称、面向普通用户和审核员的说明口径。",
            "- 每个模块先说明页面用途，再说明用户操作步骤，最后说明操作完成后的页面反馈或业务结果。",
            "- 角色章节按照普通用户、审核员、管理员划分，本手册对应调整为项目经理、能效工程师、系统管理员。",
            "- 避免代码、接口、组件等开发视角，改用“页面、按钮、列表、结果、报告”等操作视角。",
        ]),
        encoding="utf-8",
    )


def write_self_check() -> None:
    checks = [
        {
            "round": 1,
            "name": "初稿生成检查",
            "result": "已按参考手册结构生成封面、目录、系统概述、运行环境、登录注册退出、三类角色操作指南和注意事项。",
        },
        {
            "round": 2,
            "name": "项目流程扩写检查",
            "result": "已覆盖首页概览、项目管理、数据采集、能效分析、综合诊断、异常问题、报告中心、项目建议、系统配置和系统管理等当前代码已实现页面。",
        },
        {
            "round": 3,
            "name": "去制式表达检查",
            "result": "已减少营销化表述，正文以页面用途、操作步骤和操作结果为主，并避开旧版命名和技术化表述。",
        },
        {
            "round": 4,
            "name": "截图占位检查",
            "result": "因本次未取得正式截图，Word 中保留可见的截图预留框和图注，便于后续替换为系统截图。",
        },
    ]
    lines = ["# 操作手册自检记录", ""]
    for check in checks:
        lines.extend([f"## 第{check['round']}轮：{check['name']}", "", check["result"], ""])
    CHECK_MD_PATH.write_text("\n".join(lines), encoding="utf-8")
    CHECK_JSON_PATH.write_text(json.dumps(checks, ensure_ascii=False, indent=2), encoding="utf-8")


def build_docx() -> None:
    doc = Document()
    set_document_sections(doc)
    configure_styles(doc)
    add_header_footer(doc)
    add_cover(doc)
    add_toc(doc)

    content_section = doc.add_section(WD_SECTION.CONTINUOUS)
    content_section.top_margin = Cm(1.8)
    content_section.bottom_margin = Cm(1.8)
    content_section.left_margin = Cm(1.8)
    content_section.right_margin = Cm(1.8)
    content_section.header_distance = Cm(1.2)
    content_section.footer_distance = Cm(1.2)
    add_manual_body(doc)
    doc.save(DOCX_PATH)


def main() -> None:
    DRAFT_DIR.mkdir(parents=True, exist_ok=True)
    FINAL_DIR.mkdir(parents=True, exist_ok=True)
    write_format_analysis()
    write_markdown()
    write_self_check()
    build_docx()
    print(DOCX_PATH)


if __name__ == "__main__":
    main()
