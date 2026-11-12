<template>
  <div class="home">
    <div class="left">
      <h2>美年大健康体检系统</h2>
      <div class="desc">
        <p>医疗健康新生态系统&nbsp;&nbsp;模式创新赢未来</p>
        <p>汇聚顶尖名医&nbsp;&nbsp;打造极简诊疗新体验</p>
      </div>
      <div class="bottom">
        <div class="remark-container">
          <div class="ball blue">1</div>
          <div class="remark">硬核科技</div>
        </div>
        <div class="remark-container">
          <div class="ball red">2</div>
          <div class="remark">精英汇聚</div>
        </div>
        <div class="remark-container">
          <div class="ball green">3</div>
          <div class="remark">深厚沉淀</div>
        </div>
      </div>
    </div>
    <div class="right">
      <img src="../../assets/home/banner.png" class="banner" />
    </div>
  </div>
</template>

<script lang="ts" setup></script>

<style lang="less" scoped>
@import url('../style.less');

.home {
  display: flex;
  justify-content: center;
  padding-top: 160px;

  .left {
    margin-right: 70px;

    h2 {
      font-size: 34px;
      color: @font-color-34;
      font-weight: bold;
      letter-spacing: 1px;
      margin-top: 15px;
    }

    .desc {
      border-left: solid 5px @bg-color-24;
      padding-left: 15px;

      p {
        font-size: 24px;
        font-weight: bold;
        color: @font-color-35;
        letter-spacing: 1px;
      }
    }

    .bottom {
      display: flex;
      justify-content: space-between;
      margin-top: 40px;

      .remark-container {
        .ball {
          width: 80px;
          height: 80px;
          border-radius: 40px;
          line-height: 80px;
          font-size: 24px;
          text-align: center;
          color: #fff;
          font-weight: bold;
        }

        .blue {
          background-color: @bg-color-32;
        }

        .red {
          background-color: @bg-color-33;
        }

        .green {
          background-color: @bg-color-34;
        }

        .remark {
          width: 100%;
          text-align: center;
          font-size: 16px;
          margin-top: 20px;
          color: @font-color-2;
        }
      }
    }
  }

  .right {
    .banner {
      width: 500px;
      height: auto;
    }
  }
}
</style>
