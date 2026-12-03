<template>
  <el-dialog title="操作日志详细" :visible.sync="visible" width="780px" append-to-body @close="$emit('update:visible', false)">
    <div class="detail-wrap">
      <!-- 基本信息 -->
      <div class="detail-card">
        <div class="detail-card-title"><i class="el-icon-info"></i> 基本信息</div>
        <el-row class="detail-row">
          <el-col :span="12">
            <div class="detail-item"><span class="detail-label">操作模块</span><span class="detail-value">{{ form.title }}</span></div>
          </el-col>
          <el-col :span="12">
            <div class="detail-item"><span class="detail-label">业务类型</span><span class="detail-value">{{ typeLabel }}</span></div>
          </el-col>
        </el-row>
        <el-row class="detail-row">
          <el-col :span="12">
            <div class="detail-item"><span class="detail-label">操作时间</span><span class="detail-value">{{ form.operTime }}</span></div>
          </el-col>
          <el-col :span="12">
            <div class="detail-item">
              <span class="detail-label">执行状态</span>
              <el-tag v-if="form.status === 0" type="success" size="small"><i class="el-icon-check"></i> 正常</el-tag>
              <el-tag v-else type="danger" size="small"><i class="el-icon-close"></i> 异常</el-tag>
            </div>
          </el-col>
        </el-row>
      </div>

      <!-- 操作人员 -->
      <div class="detail-card">
        <div class="detail-card-title"><i class="el-icon-user"></i> 操作人员</div>
        <el-row class="detail-row">
          <el-col :span="12">
            <div class="detail-item"><span class="detail-label">操作人员</span><span class="detail-value">{{ form.operName }}</span></div>
          </el-col>
          <el-col :span="12" v-if="form.deptName">
            <div class="detail-item"><span class="detail-label">所属部门</span><span class="detail-value">{{ form.deptName }}</span></div>
          </el-col>
        </el-row>
        <el-row class="detail-row">
          <el-col :span="24">
            <div class="detail-item">
              <span class="detail-label">操作地址</span>
              <span class="detail-value">{{ form.operIp }}&nbsp;&nbsp;<span class="detail-location">{{ form.operLocation }}</span></span>
            </div>
          </el-col>
        </el-row>
      </div>

      <!-- 请求信息 -->
      <div class="detail-card">
        <div class="detail-card-title"><i class="el-icon-sort"></i> 请求信息</div>
        <el-row class="detail-row">
          <el-col :span="24">
            <div class="detail-item">
              <span class="detail-label">请求地址</span>
              <span class="detail-value">
                <span :class="'method-tag method-' + form.requestMethod">{{ form.requestMethod }}</span>
                {{ form.operUrl }}
              </span>
            </div>
          </el-col>
        </el-row>
        <el-row class="detail-row">
          <el-col :span="24">
            <div class="detail-item"><span class="detail-label">操作方法</span><span class="detail-value mono">{{ form.method }}</span></div>
          </el-col>
        </el-row>
        <el-row class="detail-row">
          <el-col :span="12">
            <div class="detail-item"><span class="detail-label">消耗时间</span><span class="detail-value">{{ form.costTime }} 毫秒</span></div>
          </el-col>
        </el-row>
      </div>

      <!-- 变更对比（新版差异日志：operParam 为 {"__diff__": {...}} 结构） -->
      <div class="detail-card" v-if="diffData">
        <div class="detail-card-title">
          <i class="el-icon-edit-outline"></i> 变更对比
          <el-tag v-if="diffData.target" size="mini" effect="plain" class="diff-target-tag">{{ diffData.target }}</el-tag>
          <el-tag size="mini" type="warning" effect="plain" class="diff-target-tag">共 {{ diffData.items.length }} 处修改</el-tag>
        </div>
        <div class="diff-table">
          <div class="diff-head">
            <div class="diff-field">修改项</div>
            <div class="diff-value-col">修改前</div>
            <div class="diff-arrow-col"></div>
            <div class="diff-value-col">修改后</div>
          </div>
          <div class="diff-row" v-for="(item, index) in diffData.items" :key="(item.field || '') + index">
            <div class="diff-field" :title="item.field">{{ item.label }}</div>
            <div class="diff-value-col">
              <el-tag v-if="item.type === 'bool'" :type="boolTagType(item.oldValue)" size="small" effect="light">{{ displayValue(item.oldValue) }}</el-tag>
              <span v-else class="diff-old" :title="item.oldValue">{{ displayValue(item.oldValue) }}</span>
            </div>
            <div class="diff-arrow-col"><i class="el-icon-right"></i></div>
            <div class="diff-value-col">
              <el-tag v-if="item.type === 'bool'" :type="boolTagType(item.newValue)" size="small" effect="light">{{ displayValue(item.newValue) }}</el-tag>
              <span v-else class="diff-new" :title="item.newValue">{{ displayValue(item.newValue) }}</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 请求参数（无变更对比的旧日志走原有展示） -->
      <div class="detail-card" v-else>
        <div class="detail-card-title"><i class="el-icon-upload2"></i> 请求参数</div>
        <div class="code-body">
          <div class="code-wrap">
            <div class="code-action">
              <el-button size="mini" icon="el-icon-copy-document" @click="copyText(form.operParam)">复制</el-button>
            </div>
            <pre class="code-pre">{{ formatJson(form.operParam) }}</pre>
          </div>
        </div>
      </div>

      <!-- 返回参数 -->
      <div class="detail-card">
        <div class="detail-card-title"><i class="el-icon-download"></i> 返回参数</div>
        <div class="code-body">
          <div class="code-wrap">
            <div class="code-action">
              <el-button size="mini" icon="el-icon-copy-document" @click="copyText(form.jsonResult)">复制</el-button>
            </div>
            <pre class="code-pre">{{ formatJson(form.jsonResult) }}</pre>
          </div>
        </div>
      </div>

      <!-- 异常信息 -->
      <div class="detail-card" v-if="form.status !== 0">
        <div class="detail-card-title error-title"><i class="el-icon-warning"></i> 异常信息</div>
        <div class="error-body">
          <div class="error-msg">{{ form.errorMsg }}</div>
        </div>
      </div>

    </div>
  </el-dialog>
</template>

<script>
export default {
  name: 'OperlogDetail',
  dicts: ['sys_oper_type'],
  props: {
    visible: { type: Boolean, default: false },
    row: { type: Object, default: () => ({}) }
  },
  computed: {
    form() { return this.row || {} },
    typeLabel() { return this.selectDictLabel(this.dict.type.sys_oper_type, this.form.businessType) || '-' },
    /**
     * 解析新版差异日志：operParam 为 {"__diff__": {target, items:[{field,label,oldValue,newValue,type}]}}。
     * 旧日志不含 __diff__ 键或解析失败时返回 null，走原有「请求参数」纯 JSON 展示。
     */
    diffData() {
      if (!this.form.operParam) return null
      try {
        const obj = JSON.parse(this.form.operParam)
        const diff = obj && obj.__diff__
        console.log(diff)
        if (diff && Array.isArray(diff.items) && diff.items.length) return diff
      } catch (e) { /* 非 JSON 或结构不符，按旧日志处理 */ }
      return null
    }
  },
  methods: {
    displayValue(value) {
      if (value === null || value === undefined || value === '') return '（空）'
      return value
    },
    boolTagType(value) {
      if (!value) return 'info'
      return /不可|关闭|隐藏|停用|失败/.test(String(value)) ? 'danger' : 'success'
    },
    formatJson(str) {
      if (!str) return '（无数据）'
      try { return JSON.stringify(JSON.parse(str), null, 2) } catch { return str }
    },
    copyText(str) {
      const text = this.formatJson(str)
      if (navigator.clipboard) {
        navigator.clipboard.writeText(text).then(() => this.$message({ message: '已复制', type: 'success', duration: 1500 }))
      } else {
        const ta = document.createElement('textarea')
        ta.value = text
        document.body.appendChild(ta)
        ta.select()
        document.execCommand('copy')
        document.body.removeChild(ta)
        this.$message({ message: '已复制', type: 'success', duration: 1500 })
      }
    }
  }
}
</script>

<style scoped>
.diff-target-tag {
  margin-left: 8px;
}
.diff-table {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  overflow: hidden;
}
.diff-head,
.diff-row {
  display: flex;
  align-items: stretch;
}
.diff-head {
  background: #f5f7fa;
  font-weight: 600;
  font-size: 13px;
  color: #606266;
}
.diff-row {
  border-top: 1px solid #ebeef5;
  font-size: 13px;
}
.diff-row:nth-of-type(odd) {
  background: #fafbfc;
}
.diff-field {
  width: 150px;
  flex-shrink: 0;
  padding: 10px 12px;
  color: #303133;
  background: #fafafa;
  border-right: 1px solid #ebeef5;
  word-break: break-all;
}
.diff-value-col {
  flex: 1;
  min-width: 0;
  padding: 8px 12px;
  display: flex;
  align-items: center;
}
.diff-arrow-col {
  width: 36px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #909399;
}
.diff-old,
.diff-new {
  display: inline-block;
  max-width: 100%;
  padding: 3px 10px;
  border-radius: 4px;
  line-height: 1.5;
  word-break: break-all;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.diff-old {
  background: #fef0f0;
  color: #c45656;
  text-decoration: line-through;
  text-decoration-color: rgba(196, 86, 86, 0.45);
}
.diff-new {
  background: #f0f9eb;
  color: #529b2e;
  font-weight: 600;
}
</style>
