package pl.edu.pw.ddm.platform.core.data

import spock.lang.Specification

class DataDescMapperSpec extends Specification {

    def "mapper is usable at runtime"() {
        expect:
        DataDescMapper.INSTANCE != null
    }

}
